package dev.iris.ssh.core.terminal

/**
 * 本地终端 PTY 的 JNI 绑定（源码见 app/src/main/cpp/localpty.c）。
 *
 * 普通 Android 应用无法从 Java 层分配伪终端，这里通过 NDK 编译的 `liblocalpty.so` 调用
 * `posix_openpt` / `fork` / `execve`，让本地 shell 运行在真正的 PTY 上：
 * 行编辑、Tab 补全、Ctrl+C、vi/top 等全屏交互程序都由 PTY 行规程与 shell 自己处理。
 */
internal object LocalPty {
    init {
        System.loadLibrary("localpty")
    }

    /**
     * 分配 PTY 并启动子进程（子进程为会话首进程、进程组组长）。
     * @return `intArrayOf(pid, masterFd)`；失败时抛出 `IOException`。
     */
    external fun nativeForkPty(
        shell: String,
        argv: Array<String>,
        env: Array<String>,
        cwd: String,
        rows: Int,
        cols: Int,
    ): IntArray?

    /** 读取 master 端：>0 字节数；-1 EOF/错误；-2 超时。 */
    external fun nativeRead(fd: Int, buffer: ByteArray, offset: Int, length: Int, timeoutMs: Int): Int

    /** 写入 master 端：返回写入字节数，失败返回 -1。 */
    external fun nativeWrite(fd: Int, buffer: ByteArray, offset: Int, length: Int): Int

    /** 更新 PTY 窗口大小。 */
    external fun nativeResize(fd: Int, rows: Int, cols: Int): Int

    /** 等待子进程退出：返回退出码（信号终止为 128+signal）；超时或未退出返回 -1。 */
    external fun nativeWaitExit(pid: Int, timeoutMs: Int): Int

    /** 挂断并回收子进程，关闭 master fd。 */
    external fun nativeDispose(pid: Int, fd: Int)
}
