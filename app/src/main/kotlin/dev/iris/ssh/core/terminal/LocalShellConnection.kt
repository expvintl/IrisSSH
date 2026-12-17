package dev.iris.ssh.core.terminal

import android.content.Context
import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.TerminalSize
import dev.iris.ssh.core.ssh.RemoteExit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 本地终端：通过 JNI 分配真实 PTY，在应用沙箱权限下运行 Android 系统 shell（`/system/bin/sh -i`）。
 *
 * 与之前的管道方案不同，PTY 让行规程与 shell 自己处理回显、行编辑、Tab 补全与 Ctrl+C 信号，
 * 因此 `vi`、`top` 等全屏交互程序以及方向键/ESC/Tab 都能正常工作（无法获得 root 权限）。
 */
class LocalShellConnection private constructor(
    private val pid: Int,
    private val masterFd: Int,
) : TerminalTransport {
    private val writeMutex = Mutex()
    private val disposed = AtomicBoolean(false)

    @Volatile
    private var closed = false

    @Volatile
    private var exitCode: Int? = null

    override fun outputFlow(): Flow<ByteArray> = channelFlow {
        val buffer = ByteArray(8192)
        while (!closed) {
            val n = runInterruptible(Dispatchers.IO) {
                LocalPty.nativeRead(masterFd, buffer, 0, buffer.size, 200)
            }
            if (n == -2) continue
            if (n <= 0) break
            send(buffer.copyOf(n))
        }
    }

    override suspend fun write(bytes: ByteArray) {
        if (closed || bytes.isEmpty()) return
        writeMutex.withLock {
            if (closed) return
            withContext(Dispatchers.IO) {
                val written = LocalPty.nativeWrite(masterFd, bytes, 0, bytes.size)
                if (written < 0) throw IOException(AppStrings.get(R.string.err_write_local_terminal))
            }
        }
    }

    override suspend fun resize(size: TerminalSize) {
        if (closed) return
        withContext(Dispatchers.IO) {
            LocalPty.nativeResize(masterFd, size.rows, size.cols)
        }
    }

    override suspend fun awaitExitInfo(timeoutMs: Long): RemoteExit? {
        exitCode?.let { return RemoteExit.ExitCode(it.toLong()) }
        val code = withTimeoutOrNull(timeoutMs + 200L) {
            withContext(Dispatchers.IO) {
                LocalPty.nativeWaitExit(pid, timeoutMs.toInt().coerceAtLeast(0))
            }
        } ?: return null
        if (code < 0) return null
        exitCode = code
        return RemoteExit.ExitCode(code.toLong())
    }

    override suspend fun disconnect() {
        closed = true
        if (!disposed.compareAndSet(false, true)) return
        withContext(NonCancellable) {
            withContext(Dispatchers.IO) {
                LocalPty.nativeDispose(pid, masterFd)
            }
        }
    }

    companion object {
        /** 启动本地 shell；失败时抛出异常，由会话管理器展示启动失败状态。 */
        fun start(context: Context, terminalType: String): LocalShellConnection {
            val home = File(context.filesDir, "home").apply { mkdirs() }
            val path = System.getenv("PATH") ?: "/system/bin:/system/xbin:/vendor/bin"
            val shell = "/system/bin/sh"
            val env = arrayOf(
                "HOME=${home.absolutePath}",
                "TMPDIR=${context.cacheDir.absolutePath}",
                "TERM=$terminalType",
                "PATH=$path",
                "SHELL=$shell",
                "LANG=en_US.UTF-8",
            )
            val result = LocalPty.nativeForkPty(
                shell = shell,
                argv = arrayOf(shell, "-i"),
                env = env,
                cwd = home.absolutePath,
                rows = 24,
                cols = 80,
            ) ?: throw IOException(AppStrings.get(R.string.err_alloc_pty))
            return LocalShellConnection(result[0], result[1])
        }
    }
}
