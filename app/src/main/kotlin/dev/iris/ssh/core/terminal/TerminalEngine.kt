package dev.iris.ssh.core.terminal

import dev.iris.ssh.core.model.TerminalSize
import kotlinx.coroutines.flow.StateFlow

/**
 * 终端引擎抽象（P0 占位，P1 基于 org.connectbot:termlib 0.4.0 实现）。
 *
 * 命名陷阱：termlib 的 `writeInput()` 是“远端 → 终端”，`onKeyboardInput` 才是“终端 → PTY”。
 * 适配层必须做方向映射，业务代码不得直接依赖 termlib 类型。
 *
 * 线程模型：
 *  - feed()/resize() 可在 IO 线程调用，实现内部串行化；
 *  - dispatch*() 必须在主线程调用；
 *  - onKeyboardInput 回调线程不得同步重入 dispatch*。
 */
interface TerminalEngine : AutoCloseable {
    val size: StateFlow<TerminalSize>
    val title: StateFlow<String?>
    val isAlternateScreen: StateFlow<Boolean>

    /** 远端输出 -> 终端。 */
    fun feed(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset)

    /** 终端网格变化 -> 远端 window-change（调用方负责 120ms 防抖）。 */
    fun resize(size: TerminalSize)

    /** 合成按键（快捷栏 / 硬件键盘）；modifiers 使用 ModifierBits。 */
    fun dispatchKey(modifiers: Int, key: Int)

    /** 文本/码点输入（IME / 快捷栏字符）。 */
    fun dispatchCharacter(modifiers: Int, codePoint: Int)

    /** 粘贴：实现需感知 bracketed paste 模式并自动包裹。 */
    fun paste(text: String)

}

/**
 * 输入出口：单写协程 + 有界队列，保证 FIFO。
 * onKeyboardInput 回调线程不可挂起，因此提供非阻塞 tryEnqueue。
 */
interface TerminalInputSink {
    fun tryEnqueue(bytes: ByteArray): Boolean
    suspend fun write(bytes: ByteArray)
    fun close()
}
