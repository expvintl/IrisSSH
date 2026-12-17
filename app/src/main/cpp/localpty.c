// 本地终端 PTY 支持：为普通应用进程分配伪终端并启动 shell。
// 编译方式见 README（NDK clang，仅 arm64-v8a；已提交预编译 liblocalpty.so）。

#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <termios.h>
#include <time.h>
#include <unistd.h>

static void throw_io(JNIEnv *env, const char *what) {
    char buf[256];
    snprintf(buf, sizeof(buf), "%s: %s", what, strerror(errno));
    jclass cls = (*env)->FindClass(env, "java/io/IOException");
    if (cls != NULL) {
        (*env)->ThrowNew(env, cls, buf);
    }
}

static char **to_c_strings(JNIEnv *env, jobjectArray arr) {
    if (arr == NULL) return NULL;
    jsize n = (*env)->GetArrayLength(env, arr);
    char **out = (char **)calloc((size_t)n + 1, sizeof(char *));
    if (out == NULL) return NULL;
    for (jsize i = 0; i < n; i++) {
        jstring s = (jstring)(*env)->GetObjectArrayElement(env, arr, i);
        if (s == NULL) {
            out[i] = strdup("");
            continue;
        }
        const char *utf = (*env)->GetStringUTFChars(env, s, NULL);
        out[i] = strdup(utf != NULL ? utf : "");
        if (utf != NULL) (*env)->ReleaseStringUTFChars(env, s, utf);
        (*env)->DeleteLocalRef(env, s);
    }
    out[n] = NULL;
    return out;
}

static void free_c_strings(char **arr) {
    if (arr == NULL) return;
    for (int i = 0; arr[i] != NULL; i++) free(arr[i]);
    free(arr);
}

static int64_t now_ms(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (int64_t)ts.tv_sec * 1000 + ts.tv_nsec / 1000000;
}

JNIEXPORT jintArray JNICALL
Java_dev_iris_ssh_core_terminal_LocalPty_nativeForkPty(
    JNIEnv *env, jobject thiz, jstring shellJ, jobjectArray argvJ, jobjectArray envJ,
    jstring cwdJ, jint rows, jint cols) {
    (void)thiz;
    const char *shell = NULL;
    const char *cwd = NULL;
    char **argv = NULL;
    char **envp = NULL;
    int master = -1;
    int slave = -1;
    pid_t pid = -1;
    char slave_name[128];
    struct winsize ws;
    jintArray out = NULL;

    shell = (*env)->GetStringUTFChars(env, shellJ, NULL);
    if (shell == NULL) goto done;
    cwd = (*env)->GetStringUTFChars(env, cwdJ, NULL);
    if (cwd == NULL) goto done;
    argv = to_c_strings(env, argvJ);
    envp = to_c_strings(env, envJ);
    if (argv == NULL || envp == NULL) {
        errno = ENOMEM;
        throw_io(env, "forkPty");
        goto done;
    }

    master = posix_openpt(O_RDWR | O_NOCTTY | O_CLOEXEC);
    if (master < 0) {
        throw_io(env, "posix_openpt");
        goto done;
    }
    if (grantpt(master) != 0 || unlockpt(master) != 0) {
        throw_io(env, "grantpt/unlockpt");
        goto done;
    }
    if (ptsname_r(master, slave_name, sizeof(slave_name)) != 0) {
        throw_io(env, "ptsname_r");
        goto done;
    }
    slave = open(slave_name, O_RDWR | O_NOCTTY | O_CLOEXEC);
    if (slave < 0) {
        throw_io(env, "open slave pty");
        goto done;
    }

    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
    ioctl(master, TIOCSWINSZ, &ws);

    pid = fork();
    if (pid < 0) {
        throw_io(env, "fork");
        goto done;
    }
    if (pid == 0) {
        // 子进程：只调用 async-signal-safe 接口，随后 execve。
        close(master);
        setsid();
        ioctl(slave, TIOCSCTTY, 0);
        dup2(slave, STDIN_FILENO);
        dup2(slave, STDOUT_FILENO);
        dup2(slave, STDERR_FILENO);
        if (slave > 2) close(slave);
        if (chdir(cwd) != 0) _exit(126);
        execve(shell, argv, envp);
        _exit(127);
    }

    close(slave);
    slave = -1;
    {
        jint result[2];
        result[0] = (jint)pid;
        result[1] = (jint)master;
        out = (*env)->NewIntArray(env, 2);
        if (out != NULL) {
            (*env)->SetIntArrayRegion(env, out, 0, 2, result);
            master = -1; // 所有权移交给 Java 侧
        }
    }

done:
    if (master >= 0) close(master);
    if (slave >= 0) close(slave);
    if (shell != NULL) (*env)->ReleaseStringUTFChars(env, shellJ, shell);
    if (cwd != NULL) (*env)->ReleaseStringUTFChars(env, cwdJ, cwd);
    free_c_strings(argv);
    free_c_strings(envp);
    return out;
}

// 返回 >0 读到的字节数；-1 EOF/错误；-2 超时或 EINTR。
JNIEXPORT jint JNICALL
Java_dev_iris_ssh_core_terminal_LocalPty_nativeRead(
    JNIEnv *env, jobject thiz, jint fd, jbyteArray buf, jint offset, jint length, jint timeoutMs) {
    (void)thiz;
    struct pollfd pfd;
    int pr;
    ssize_t n;
    jbyte tmp[8192];

    pfd.fd = fd;
    pfd.events = POLLIN;
    pfd.revents = 0;
    pr = poll(&pfd, 1, timeoutMs);
    if (pr == 0) return -2;
    if (pr < 0) return errno == EINTR ? -2 : -1;
    if (length <= 0) return 0;
    if (length > (jint)sizeof(tmp)) length = (jint)sizeof(tmp);
    n = read(fd, tmp, (size_t)length);
    if (n > 0) {
        (*env)->SetByteArrayRegion(env, buf, offset, (jsize)n, tmp);
        return (jint)n;
    }
    if (n == 0) return -1;
    if (errno == EINTR || errno == EAGAIN || errno == EWOULDBLOCK) return -2;
    return -1;
}

JNIEXPORT jint JNICALL
Java_dev_iris_ssh_core_terminal_LocalPty_nativeWrite(
    JNIEnv *env, jobject thiz, jint fd, jbyteArray buf, jint offset, jint length) {
    (void)thiz;
    jbyte *bytes;
    jint total = 0;
    if (length <= 0) return 0;
    bytes = (*env)->GetByteArrayElements(env, buf, NULL);
    if (bytes == NULL) return -1;
    while (total < length) {
        ssize_t n = write(fd, bytes + offset + total, (size_t)(length - total));
        if (n > 0) {
            total += (jint)n;
        } else if (n < 0 && errno == EINTR) {
            continue;
        } else {
            total = -1;
            break;
        }
    }
    (*env)->ReleaseByteArrayElements(env, buf, bytes, JNI_ABORT);
    return total;
}

JNIEXPORT jint JNICALL
Java_dev_iris_ssh_core_terminal_LocalPty_nativeResize(
    JNIEnv *env, jobject thiz, jint fd, jint rows, jint cols) {
    (void)env;
    (void)thiz;
    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
    return ioctl(fd, TIOCSWINSZ, &ws) == 0 ? 0 : -1;
}

// 等待子进程退出：返回退出码（被信号终止返回 128+signal）；超时或未退出返回 -1。
JNIEXPORT jint JNICALL
Java_dev_iris_ssh_core_terminal_LocalPty_nativeWaitExit(
    JNIEnv *env, jobject thiz, jint pid, jint timeoutMs) {
    (void)env;
    (void)thiz;
    int64_t deadline = now_ms() + (timeoutMs > 0 ? timeoutMs : 0);
    int status = 0;
    for (;;) {
        pid_t r = waitpid((pid_t)pid, &status, WNOHANG);
        if (r == (pid_t)pid) {
            if (WIFEXITED(status)) return WEXITSTATUS(status);
            if (WIFSIGNALED(status)) return 128 + WTERMSIG(status);
            return 0;
        }
        if (r < 0) {
            if (errno == EINTR) continue;
            return -1;
        }
        if (now_ms() >= deadline) return -1;
        usleep(10000);
    }
}

// 断开连接：向进程组发送 SIGHUP，等待短暂时间后强杀，最后关闭 master fd。
JNIEXPORT void JNICALL
Java_dev_iris_ssh_core_terminal_LocalPty_nativeDispose(
    JNIEnv *env, jobject thiz, jint pid, jint fd) {
    (void)env;
    (void)thiz;
    if (pid > 0) {
        int64_t deadline = now_ms() + 300;
        int status = 0;
        kill(-(pid_t)pid, SIGHUP);
        for (;;) {
            pid_t r = waitpid((pid_t)pid, &status, WNOHANG);
            if (r == (pid_t)pid) break;
            if (r < 0 && errno == ECHILD) break;
            if (now_ms() >= deadline) {
                kill(-(pid_t)pid, SIGKILL);
                waitpid((pid_t)pid, &status, 0);
                break;
            }
            usleep(10000);
        }
    }
    if (fd >= 0) close(fd);
}
