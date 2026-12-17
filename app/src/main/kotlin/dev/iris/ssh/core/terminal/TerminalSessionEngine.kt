package dev.iris.ssh.core.terminal

import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.sp
import dev.iris.ssh.core.model.TerminalSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.connectbot.terminal.ModifierManager
import org.connectbot.terminal.Terminal
import org.connectbot.terminal.TerminalEmulator
import org.connectbot.terminal.TerminalEmulatorFactory

/**
 * termlib 适配层。
 *
 * 方向约定（容易接反，务必注意）：
 *  - [feed] → termlib `TerminalEmulator.writeInput()`：远端数据进入终端；
 *  - `TerminalEmulatorFactory.create(onKeyboardInput = ...)` → 终端按键字节发往 SSH。
 */
class TerminalSessionEngine(
    initialRows: Int = 24,
    initialCols: Int = 80,
    initialPalette: TerminalPalette,
    onInput: (ByteArray) -> Unit,
    onSizeChanged: (TerminalSize) -> Unit = {},
    onBell: () -> Unit = {},
) : TerminalEngine {
    private val _size = MutableStateFlow(TerminalSize(initialRows, initialCols))
    override val size: StateFlow<TerminalSize> = _size
    override val title: StateFlow<String?> = MutableStateFlow(null)
    override val isAlternateScreen: StateFlow<Boolean> = MutableStateFlow(false)

    @Volatile
    var palette: TerminalPalette = initialPalette
        private set

    private val emulator: TerminalEmulator = TerminalEmulatorFactory.create(
        looper = android.os.Looper.getMainLooper(),
        initialRows = initialRows,
        initialCols = initialCols,
        defaultForeground = Color(initialPalette.foreground),
        defaultBackground = Color(initialPalette.background),
        onKeyboardInput = { data -> onInput(data) },
        onBell = onBell,
        onResize = { dims ->
            val newSize = TerminalSize(dims.rows, dims.columns, dims.widthPixels, dims.heightPixels)
            _size.value = newSize
            onSizeChanged(newSize)
        },
        autoDetectUrls = true,
    ).also { emulator ->
        emulator.setDefaultColors(initialPalette.foreground, initialPalette.background)
        emulator.setAnsiPalette(initialPalette.ansi)
    }

    override fun feed(bytes: ByteArray, offset: Int, length: Int) {
        emulator.writeInput(bytes, offset, length)
    }

    override fun resize(size: TerminalSize) {
        emulator.resize(size.rows, size.cols)
    }

    override fun dispatchKey(modifiers: Int, key: Int) {
        emulator.dispatchKey(modifiers, key)
    }

    override fun dispatchCharacter(modifiers: Int, codePoint: Int) {
        emulator.dispatchCharacter(modifiers, codePoint)
    }

    override fun paste(text: String) {
        emulator.pasteText(text)
    }

    override fun close() {
        emulator.close()
    }

    fun applyPalette(newPalette: TerminalPalette) {
        palette = newPalette
        emulator.setDefaultColors(newPalette.foreground, newPalette.background)
        emulator.setAnsiPalette(newPalette.ansi)
    }

    /**
     * 终端画布。fontSize 改变时由调用方使用 `key(fontSize)` 重建本组合函数。
     */
    @Composable
    fun Surface(
        modifier: Modifier = Modifier,
        fontSizeSp: Float,
        showSoftKeyboard: Boolean,
        modifierManager: ModifierManager?,
        focusRequester: FocusRequester,
        onTap: () -> Unit,
        onImeVisibilityChanged: (Boolean) -> Unit,
        onUrlClick: (String) -> Unit,
        resizeSuspended: Boolean = false,
        typeface: Typeface = Typeface.MONOSPACE,
        palette: TerminalPalette = this.palette,
    ) {
        val clipboard = LocalClipboardManager.current
        Terminal(
            terminalEmulator = emulator,
            modifier = modifier,
            typeface = typeface,
            initialFontSize = fontSizeSp.sp,
            minFontSize = 8.sp,
            maxFontSize = 30.sp,
            backgroundColor = Color(palette.background),
            foregroundColor = Color(palette.foreground),
            selectionBackgroundColor = Color(palette.selectionBackground),
            selectionForegroundColor = Color(palette.foreground),
            keyboardEnabled = true,
            showSoftKeyboard = showSoftKeyboard,
            focusRequester = focusRequester,
            onTerminalTap = onTap,
            onImeVisibilityChanged = onImeVisibilityChanged,
            modifierManager = modifierManager,
            onHyperlinkClick = onUrlClick,
            onPasteRequest = {
                clipboard.getText()?.text?.let { text -> emulator.pasteText(text) }
            },
            resizeSuspended = resizeSuspended,
        )
    }
}
