package dev.iris.ssh.feature.terminal

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import kotlin.math.abs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import android.view.WindowManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.HostKeyPromptInfo
import dev.iris.ssh.core.model.ModifierBits
import dev.iris.ssh.core.model.ModifierKey
import dev.iris.ssh.core.model.ModifierSnapshot
import dev.iris.ssh.core.model.SessionState
import dev.iris.ssh.core.terminal.StickyModifierState
import dev.iris.ssh.core.terminal.TerminalKeys
import dev.iris.ssh.core.terminal.TerminalPalette
import dev.iris.ssh.core.terminal.TerminalSessionEngine
import kotlinx.coroutines.flow.StateFlow

/** 终端页需要的会话视图模型（由 App 层从 SessionHandle 映射，避免 feature 依赖 service 模块）。 */
data class TerminalSessionUi(
    val id: String,
    val title: String,
    val hostName: String,
    val engine: TerminalSessionEngine,
    val state: StateFlow<SessionState>,
    val prompt: StateFlow<HostKeyPromptInfo?>,
    val error: StateFlow<String?>,
)

/**
 * 终端主界面：会话标签（多会话时才显示）、终端画布、断线/重连遮罩、主机密钥确认、
 * 以及位于 IME 上方的快捷按键排（SHIFT/CTRL/ALT 粘滞与锁定 + 符号上档 + 长按连发）。
 * 不设顶栏工具栏，配色/字体/字号统一在“设置”页调整，尽量把高度留给终端。
 */
@Composable
fun TerminalScreen(
    sessions: List<TerminalSessionUi>,
    activeId: String?,
    defaultFontSizeSp: Float,
    palette: TerminalPalette,
    keepScreenOn: Boolean = true,
    typeface: android.graphics.Typeface = android.graphics.Typeface.MONOSPACE,
    onSelectSession: (String) -> Unit,
    onDisconnect: (String) -> Unit,
    onRetry: (String) -> Unit,
    onRespondHostKey: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var leaving by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val rootView = LocalView.current

    fun hideImeAndClearFocus() {
        runCatching { focusManager.clearFocus(force = true) }
        val window = rootView.context.findActivity()?.window
        if (window != null) {
            runCatching {
                WindowCompat.getInsetsController(window, rootView).hide(WindowInsetsCompat.Type.ime())
            }
        }
        rootView.post {
            val focused = rootView.findFocus()
            if (focused != null && focused !== rootView) focused.clearFocus()
        }
    }

    // 离开终端页（返回、保持后台、会话退出等）时收起软键盘并清理焦点，
    // 避免回到上一页后软键盘仍停留在屏幕上。
    DisposableEffect(Unit) {
        onDispose { hideImeAndClearFocus() }
    }

    // 终端页打开期间按设置保持屏幕常亮（通过窗口标志，不修改系统设置）。
    DisposableEffect(keepScreenOn) {
        val window = rootView.context.findActivity()?.window
        if (window != null && keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val active = sessions.firstOrNull { it.id == activeId } ?: sessions.firstOrNull()
    if (active == null) {
        LaunchedEffect(Unit) {
            hideImeAndClearFocus()
            if (!leaving) onBack()
        }
        return
    }

    val state by active.state.collectAsState()
    val prompt by active.prompt.collectAsState()
    val error by active.error.collectAsState()

    var showKeyboard by remember(active.id) { mutableStateOf(true) }
    // 实际 IME 可见性（由 termlib 的 onImeVisibilityChanged 同步），用于判断单击是否应切换快捷栏。
    var imeVisible by remember(active.id) { mutableStateOf(false) }
    var showKeyBar by remember(active.id) { mutableStateOf(true) }
    var fnMode by remember(active.id) { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    val sticky = remember(active.id) { StickyModifierState() }
    val focusRequester = remember(active.id) { FocusRequester() }
    val fontSize = defaultFontSizeSp.coerceIn(5f, 30f)
    val index = sessions.indexOfFirst { it.id == active.id }

    // 设置页修改配色后，实时应用到所有运行中的终端。
    LaunchedEffect(palette) {
        sessions.forEach { it.engine.applyPalette(palette) }
    }

    // 终端背景铺到状态栏下方，按配色明暗调整状态栏图标颜色；离开终端时恢复主题设置。
    val view = LocalView.current
    DisposableEffect(palette) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousLightStatusBars = controller?.isAppearanceLightStatusBars
        if (controller != null) {
            controller.isAppearanceLightStatusBars = Color(palette.background).luminance() > 0.5f
        }
        onDispose {
            if (controller != null && previousLightStatusBars != null) {
                controller.isAppearanceLightStatusBars = previousLightStatusBars
            }
        }
    }

    // 系统返回键：不直接退出终端，而是询问断开还是保持后台连接。
    BackHandler { showExitDialog = true }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.action_back)) },
            text = {
                Text(stringResource(R.string.exit_dialog_message, active.title))
            },
            buttons = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { showExitDialog = false }) { Text(stringResource(R.string.action_cancel)) }
                    TextButton(onClick = {
                        showExitDialog = false
                        leaving = true
                        hideImeAndClearFocus()
                        onDisconnect(active.id)
                        onBack()
                    }) { Text(stringResource(R.string.action_disconnect)) }
                    TextButton(onClick = {
                        showExitDialog = false
                        onBack()
                    }) { Text(stringResource(R.string.action_keep_background)) }
                }
            },
        )
    }

    val hostPrompt = prompt
    if (hostPrompt != null) {
        HostKeyDialog(
            prompt = hostPrompt,
            onAccept = { onRespondHostKey(active.id, true) },
            onReject = { onRespondHostKey(active.id, false) },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        backgroundColor = Color(palette.background),
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().statusBarsPadding()) {
            // 只有多会话时才显示会话标签，单会话直接把全部高度留给终端。
            if (sessions.size > 1) {
                val tabs = rememberLazyListState()
                LaunchedEffect(active.id, index) {
                    val layout = tabs.layoutInfo
                    val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
                    if (item == null || item.offset < 0 || item.offset + item.size > layout.viewportEndOffset) {
                        tabs.animateScrollToItem(index)
                    }
                }
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(MaterialTheme.colors.surface),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(sessions, key = { it.id }) { session ->
                        val selected = session.id == active.id
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (selected) MaterialTheme.colors.primary.copy(alpha = 0.14f)
                                    else Color.Transparent,
                                )
                                .clickable { onSelectSession(session.id) }
                                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.subtitle2,
                                color = if (selected) MaterialTheme.colors.primary else MaterialTheme.colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 132.dp),
                            )
                            IconButton(
                                onClick = { onDisconnect(session.id) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = stringResource(R.string.action_close_session),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 终端画布 + 状态遮罩
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(active.id, sessions.map { it.id }) {
                        if (sessions.size < 2) return@pointerInput
                        // 仅接管单指横向滑动，留出长按选择、双指缩放和纵向回看。
                        awaitEachGesture {
                            val down = awaitFirstDown(false, PointerEventPass.Initial)
                            var dragging = false
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull()
                                    ?: break
                                val delta = change.position - down.position
                                if (!dragging) {
                                    if (change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) break
                                    if (abs(delta.y) > viewConfiguration.touchSlop) break
                                    dragging = abs(delta.x) > viewConfiguration.touchSlop * 2
                                }
                                if (dragging) change.consume()
                                if (!change.pressed) {
                                    if (dragging && abs(delta.x) > 56.dp.toPx() && abs(delta.x) > abs(delta.y) * 2) {
                                        sessions.getOrNull(index + if (delta.x < 0) 1 else -1)?.let { onSelectSession(it.id) }
                                    }
                                    break
                                }
                            }
                        }
                    }
                    .background(Color(palette.background)),
            ) {
                key(active.id, fontSize) {
                    active.engine.Surface(
                        modifier = Modifier.fillMaxSize(),
                        fontSizeSp = fontSize,
                        showSoftKeyboard = showKeyboard,
                        modifierManager = sticky,
                        focusRequester = focusRequester,
                        onTap = {
                            // 只有软键盘已经显示时才切换快捷栏显隐；键盘尚未弹出时，
                            // 这次单击只负责唤起键盘，避免“键盘还没出来，快捷栏先被隐藏”。
                            val toggleKeyBar = imeVisible
                            showKeyboard = true
                            focusRequester.requestFocus()
                            if (toggleKeyBar) showKeyBar = !showKeyBar
                        },
                        onImeVisibilityChanged = { visible ->
                            showKeyboard = visible
                            imeVisible = visible
                            if (!visible) {
                                // 收起软键盘后立即清除输入视图焦点：否则聚焦的 ImeInputView 会让下一次
                                // 系统返回键先被用于清理焦点/IME 状态（表现就是键盘收起后还要多按 2~3 次
                                // 才弹出退出确认框），BackHandler 收不到。再次点击终端时 onTap 会重新请求
                                // 焦点并弹出键盘。
                                focusManager.clearFocus(force = true)
                                rootView.post {
                                    val focused = rootView.findFocus()
                                    if (focused != null && focused !== rootView) focused.clearFocus()
                                }
                            }
                        },
                        onUrlClick = { url -> openUrl(context, url) },
                        typeface = typeface,
                        palette = palette,
                    )
                }
                if (state !is SessionState.Connected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Card(
                            shape = RoundedCornerShape(4.dp),
                            elevation = 8.dp,
                            backgroundColor = MaterialTheme.colors.surface,
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                when (val s = state) {
                                    is SessionState.Connecting -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(32.dp),
                                            strokeWidth = 3.dp,
                                        )
                                        Text(stringResource(R.string.state_connecting), style = MaterialTheme.typography.body1)
                                    }
                                    is SessionState.Reconnecting -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(32.dp),
                                            strokeWidth = 3.dp,
                                        )
                                        Text(
                                            stringResource(R.string.state_reconnecting, s.attempt, s.maxAttempts),
                                            style = MaterialTheme.typography.body1,
                                        )
                                        error?.let { Text(it, style = MaterialTheme.typography.caption) }
                                        TextButton(onClick = { onDisconnect(active.id) }) { Text(stringResource(R.string.action_disconnect_short)) }
                                    }
                                    is SessionState.Failed -> {
                                        Text(stringResource(R.string.state_connection_failed), style = MaterialTheme.typography.subtitle1)
                                        Text(
                                            text = s.message,
                                            style = MaterialTheme.typography.body2,
                                            color = MaterialTheme.colors.error,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { onRetry(active.id) }) { Text(stringResource(R.string.action_retry)) }
                                            TextButton(onClick = { onDisconnect(active.id) }) { Text(stringResource(R.string.action_close)) }
                                        }
                                    }
                                    is SessionState.Disconnected -> {
                                        Text(stringResource(R.string.state_disconnected), style = MaterialTheme.typography.subtitle1)
                                        Text(s.reason, style = MaterialTheme.typography.body2)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { onRetry(active.id) }) { Text(stringResource(R.string.action_reconnect)) }
                                            TextButton(onClick = { onDisconnect(active.id) }) { Text(stringResource(R.string.action_close)) }
                                        }
                                    }
                                    is SessionState.Connected -> Unit
                                }
                            }
                        }
                    }
                }
            }

            // 快捷按键排（位于 IME 上方）；软键盘已显示时单击终端画布可切换显示/隐藏，
            // 隐藏后终端可视区域更大；键盘未显示时单击只负责唤起键盘。
            if (showKeyBar) {
                TerminalKeyBar(
                    sticky = sticky,
                    engine = active.engine,
                    showKeyboard = showKeyboard,
                    fnMode = fnMode,
                    onToggleFn = { fnMode = !fnMode },
                    onToggleKeyboard = {
                        showKeyboard = !showKeyboard
                        if (showKeyboard) focusRequester.requestFocus()
                    },
                )
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun HostKeyDialog(prompt: HostKeyPromptInfo, onAccept: () -> Unit, onReject: () -> Unit) {
    AlertDialog(
        onDismissRequest = onReject,
        title = { Text(stringResource(if (prompt.changed) R.string.host_key_changed_title else R.string.host_key_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${prompt.host}:${prompt.port} · ${prompt.keyType}",
                    style = MaterialTheme.typography.subtitle2,
                )
                Text(
                    text = prompt.fingerprint,
                    style = MaterialTheme.typography.body2,
                    fontFamily = FontFamily.Monospace,
                )
                if (prompt.changed) {
                    Text(
                        stringResource(R.string.host_key_changed_message),
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colors.error,
                    )
                    prompt.oldFingerprint?.let { old ->
                        Text(
                            text = stringResource(R.string.fingerprint_old, old),
                            style = MaterialTheme.typography.caption,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                } else {
                    Text(
                        stringResource(R.string.host_key_first_message),
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.7f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAccept) { Text(stringResource(if (prompt.changed) R.string.action_trust_new_key else R.string.action_trust_and_continue)) }
        },
        dismissButton = {
            TextButton(onClick = onReject) { Text(stringResource(R.string.action_reject)) }
        },
    )
}

private fun dispatchVTerm(engine: TerminalSessionEngine, sticky: StickyModifierState, keyCode: Int) {
    engine.dispatchKey(sticky.bits, keyCode)
    sticky.clearTransients()
}

private fun dispatchChar(engine: TerminalSessionEngine, sticky: StickyModifierState, base: String, shifted: String) {
    val modifiers = sticky.bits
    val text = if ((modifiers and ModifierBits.SHIFT) != 0) shifted else base
    text.codePoints().forEach { codePoint -> engine.dispatchCharacter(modifiers, codePoint) }
    sticky.clearTransients()
}

private val SYMBOL_KEYS = mapOf(
    "/" to "?",
    "|" to "\\",
    "-" to "_",
)

/**
 * 双行快捷按键排（参考 JuiceSSH 布局并补齐 SHIFT 粘滞/锁定）：
 *
 * 普通模式：
 *   ESC  /  |  -  HOME  ↑  END  PGUP  FN
 *   TAB CTRL ALT SHIFT ← ↓ → PGDN  ⌨
 * FN 模式（点 FN 切换，按钮高亮）：
 *   ESC  F1 F2 F3 F4 F5 F6 F7  FN
 *   TAB CTRL ALT SHIFT F8 F9 F10 F11 F12
 */
@Composable
private fun TerminalKeyBar(
    sticky: StickyModifierState,
    engine: TerminalSessionEngine,
    showKeyboard: Boolean,
    fnMode: Boolean,
    onToggleFn: () -> Unit,
    onToggleKeyboard: () -> Unit,
) {
    val snapshot by sticky.snapshot.collectAsState()
    val shiftActive = ModifierKey.SHIFT in snapshot.armed || ModifierKey.SHIFT in snapshot.locked

    fun symbolLabel(symbol: String): String = if (shiftActive) SYMBOL_KEYS[symbol] ?: symbol else symbol

    Surface(elevation = 4.dp, color = MaterialTheme.colors.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeyCell("ESC", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.ESCAPE) }
                if (fnMode) {
                    for (i in 1..7) {
                        val code = TerminalKeys.F1 + (i - 1)
                        KeyCell("F$i", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, code) }
                    }
                } else {
                    for (symbol in listOf("/", "|", "-")) {
                        KeyCell(symbolLabel(symbol), Modifier.weight(1f)) {
                            dispatchChar(engine, sticky, symbol, SYMBOL_KEYS[symbol] ?: symbol)
                        }
                    }
                    KeyCell("HOME", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.HOME) }
                    KeyCell("↑", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.UP) }
                    KeyCell("END", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.END) }
                    KeyCell("PGUP", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.PAGEUP) }
                }
                ToggleCell("FN", active = fnMode, modifier = Modifier.weight(1f), onClick = onToggleFn)
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeyCell("TAB", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.TAB) }
                ModifierCell("CTRL", ModifierKey.CTRL, sticky, snapshot, Modifier.weight(1f))
                ModifierCell("ALT", ModifierKey.ALT, sticky, snapshot, Modifier.weight(1f))
                ModifierCell("SHIFT", ModifierKey.SHIFT, sticky, snapshot, Modifier.weight(1f))
                if (fnMode) {
                    for (i in 8..12) {
                        val code = TerminalKeys.F1 + (i - 1)
                        KeyCell("F$i", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, code) }
                    }
                } else {
                    KeyCell("←", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.LEFT) }
                    KeyCell("↓", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.DOWN) }
                    KeyCell("→", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.RIGHT) }
                    KeyCell("PGDN", Modifier.weight(1f)) { dispatchVTerm(engine, sticky, TerminalKeys.PAGEDOWN) }
                    TextButton(
                        onClick = onToggleKeyboard,
                        modifier = Modifier.weight(1f).height(40.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_keyboard),
                            contentDescription = stringResource(if (showKeyboard) R.string.action_hide_keyboard else R.string.action_show_keyboard),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colors.onSurface,
                        )
                    }
                }
            }
        }
    }
}

/** 快捷按键长按后的连续触发间隔（毫秒）。 */
private const val KEY_REPEAT_INTERVAL_MS = 70L

/**
 * 快捷按键：单击触发一次；长按超过系统长按阈值后先触发一次，再每 [KEY_REPEAT_INTERVAL_MS]
 * 连续触发，直到抬手或手势取消（用于方向键翻阅、Tab 补全、Backspace/Delete 连删等）。
 */
@Composable
private fun KeyCell(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val currentOnClick by rememberUpdatedState(onClick)
    var pressed by remember { mutableStateOf(false) }
    val background = if (pressed) {
        MaterialTheme.colors.onSurface.copy(alpha = 0.12f)
    } else {
        Color.Transparent
    }
    Box(
        modifier = modifier
            .height(38.dp)
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    try {
                        var up: PointerInputChange? = null
                        val timedOut = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            up = waitForUpOrCancellation()
                            true
                        } == null
                        if (!timedOut) {
                            val released = up
                            if (released != null) {
                                released.consume()
                                currentOnClick()
                            }
                        } else {
                            // 长按：到达阈值先触发一次，之后按固定间隔重复，直到抬手或取消。
                            currentOnClick()
                            while (true) {
                                val finished = withTimeoutOrNull(KEY_REPEAT_INTERVAL_MS) {
                                    waitForUpOrCancellation()?.also { it.consume() }
                                    true
                                } != null
                                if (finished) break
                                currentOnClick()
                            }
                        }
                    } finally {
                        pressed = false
                    }
                }
            }
            .semantics {
                contentDescription = label
                role = Role.Button
                onClick {
                    currentOnClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colors.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun ToggleCell(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        contentPadding = PaddingValues(0.dp),
        shape = RoundedCornerShape(4.dp),
        colors = if (active) {
            ButtonDefaults.textButtonColors(
                backgroundColor = MaterialTheme.colors.primary,
                contentColor = MaterialTheme.colors.onPrimary,
            )
        } else {
            ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colors.onSurface)
        },
    ) {
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun ModifierCell(
    label: String,
    key: ModifierKey,
    sticky: StickyModifierState,
    snapshot: ModifierSnapshot,
    modifier: Modifier = Modifier,
) {
    val armed = key in snapshot.armed
    val locked = key in snapshot.locked
    val active = armed || locked
    val background = when {
        locked -> MaterialTheme.colors.primary
        armed -> MaterialTheme.colors.primary.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val foreground = when {
        locked -> MaterialTheme.colors.onPrimary
        armed -> MaterialTheme.colors.primary
        else -> MaterialTheme.colors.onSurface
    }
    val stateText = if (locked) stringResource(R.string.key_locked) else if (armed) stringResource(R.string.key_single) else stringResource(R.string.action_close)
    Box(
        modifier = modifier
            .height(38.dp)
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .border(
                width = 1.dp,
                color = if (active) MaterialTheme.colors.primary else Color.Transparent,
                shape = RoundedCornerShape(4.dp),
            )
            .pointerInput(key) {
                // 不使用 detectTapGestures(onTap, onDoubleTap)：一旦注册 onDoubleTap，
                // 每次单击都要等双击超时（~300ms）才回调 onTap，导致快速按 Ctrl+C 时
                // 修饰键尚未生效而直接输入 c。这里在抬手时立即应用单击，再在双击
                // 窗口内等待第二击：若等到了则升级为锁定（原本已锁定则保持解锁）。
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                    up.consume()
                    val wasLocked = key in sticky.snapshot.value.locked
                    sticky.toggle(key)
                    val secondUp = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                        val secondDown = awaitFirstDown(requireUnconsumed = false)
                        secondDown.consume()
                        waitForUpOrCancellation()?.also { it.consume() }
                    }
                    if (secondUp != null && !wasLocked) {
                        sticky.toggleLock(key)
                    }
                }
            }
            .semantics { contentDescription = "$label，$stateText" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = foreground,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
