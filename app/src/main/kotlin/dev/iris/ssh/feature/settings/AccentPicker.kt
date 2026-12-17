package dev.iris.ssh.feature.settings

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.iris.ssh.app.R
import dev.iris.ssh.core.designsystem.theme.IrisColors
import dev.iris.ssh.core.designsystem.theme.LocalIrisBarColors
import java.util.Locale

private val accents = listOf(
    R.string.accent_teal to 0xFF00695C.toInt(), R.string.accent_forest to 0xFF2E7D32.toInt(),
    R.string.accent_ocean to 0xFF1565C0.toInt(), R.string.accent_indigo to 0xFF3949AB.toInt(),
    R.string.accent_violet to 0xFF7B1FA2.toInt(), R.string.accent_rose to 0xFFC2185B.toInt(),
    R.string.accent_vermilion to 0xFFD32F2F.toInt(), R.string.accent_orange to 0xFFEF6C00.toInt(),
    R.string.accent_amber to 0xFFFFB300.toInt(), R.string.accent_bluegray to 0xFF455A64.toInt(),
)

internal fun formatHex(argb: Int): String = String.format(Locale.ROOT, "#%06X", argb and 0xFFFFFF)

internal fun parseHex(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || !digits.all { it in "0123456789abcdefABCDEF" }) return null
    return digits.toInt(16) or 0xFF000000.toInt()
}

@Composable
internal fun AccentPicker(selected: Int?, onChange: (Int?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val bar = LocalIrisBarColors.current
    val current = bar.background.toArgb()
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.accent_section), Modifier.weight(1f), style = MaterialTheme.typography.subtitle1)
            TextButton(onClick = { onChange(null) }, enabled = selected != null) { Text(stringResource(R.string.action_reset_default)) }
        }
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), maxItemsInEachRow = 5) {
            accents.forEach { (nameRes, argb) ->
                val name = stringResource(nameRes)
                val color = Color(argb)
                Box(
                    modifier = Modifier.weight(1f).sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape).selectable(current == argb, role = Role.RadioButton) { onChange(argb) }
                        .semantics { contentDescription = "$name ${formatHex(argb)}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(34.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                        if (argb == current) Icon(Icons.Default.Check, null, tint = IrisColors.foreground(color))
                    }
                }
            }
        }
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Box(Modifier.size(18.dp).background(bar.background, CircleShape).border(1.dp, MaterialTheme.colors.onSurface.copy(alpha = 0.25f), CircleShape))
            Text(stringResource(R.string.action_custom_color), Modifier.padding(horizontal = 10.dp))
            Text(formatHex(current), fontFamily = FontFamily.Monospace)
        }
    }
    if (open) {
        AccentDialog(
            initial = current,
            onDismiss = { open = false },
            onApply = { argb ->
                open = false
                onChange(argb)
            },
        )
    }
}

@Immutable
private data class Hsv(val hue: Float, val saturation: Float, val value: Float) {
    fun color(): Color = Color.hsv(hue, saturation, value)
}

/**
 * 取色器状态独立持有：拖动时只更新 hsv，让 Canvas 的 draw 阶段按快照失效，
 * 不触发整个对话框重组；HEX 在拖动结束时才同步，避免每帧刷新输入框。
 */
@Stable
private class AccentEditorState(initial: Int) {
    var hsv by mutableStateOf(initial.toHsv())
        private set
    var hex by mutableStateOf(formatHex(initial))
        private set
    var hexValid by mutableStateOf(true)
        private set

    fun setPanel(saturation: Float, value: Float) {
        hsv = hsv.copy(saturation = saturation, value = value)
    }

    fun setHue(hue: Float) {
        hsv = hsv.copy(hue = hue)
    }

    /** 拖动结束或点击确认时同步 HEX 文本。 */
    fun commitHex() {
        hex = formatHex(hsv.color().toArgb())
        hexValid = true
    }

    fun onHexChange(text: String) {
        hex = text
        val argb = parseHex(text)
        hexValid = argb != null
        if (argb != null) {
            val parsed = argb.toHsv()
            hsv = hsv.copy(
                hue = if (parsed.saturation > 0f) parsed.hue else hsv.hue,
                saturation = parsed.saturation,
                value = parsed.value,
            )
        }
    }
}

private fun Int.toHsv(): Hsv {
    val array = FloatArray(3)
    AndroidColor.colorToHSV(this, array)
    return Hsv(array[0], array[1], array[2])
}

@Composable
private fun AccentDialog(initial: Int, onDismiss: () -> Unit, onApply: (Int) -> Unit) {
    val state = remember { AccentEditorState(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_accent_title)) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                ColorPreview(state)
                Spacer(Modifier.height(12.dp))
                SaturationValuePanel(state)
                Spacer(Modifier.height(4.dp))
                HueSlider(state)
                HexInput(state)
            }
        },
        confirmButton = {
            TextButton(
                enabled = state.hexValid,
                onClick = { parseHex(state.hex)?.let(onApply) },
            ) { Text(stringResource(R.string.action_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ColorPreview(state: AccentEditorState) {
    Box(
        Modifier.fillMaxWidth().height(44.dp).clip(MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(state.hsv.color())
        }
        PreviewLabel(state)
    }
}

@Composable
private fun PreviewLabel(state: AccentEditorState) {
    Text(stringResource(R.string.preview_top_bar), color = IrisColors.foreground(state.hsv.color()))
}

@Composable
private fun SaturationValuePanel(state: AccentEditorState) {
    val panelDesc = stringResource(R.string.sv_panel_desc)
    Canvas(
        Modifier.fillMaxWidth().height(148.dp).clip(MaterialTheme.shapes.small)
            .semantics { contentDescription = panelDesc }
            .pointerInput(state) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val height = size.height.toFloat().coerceAtLeast(1f)
                    fun update(position: Offset) {
                        state.setPanel(
                            saturation = (position.x / width).coerceIn(0f, 1f),
                            value = 1f - (position.y / height).coerceIn(0f, 1f),
                        )
                    }
                    update(down.position)
                    down.consume()
                    var point = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    while (point != null && point.pressed) {
                        update(point.position)
                        point.consume()
                        point = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    }
                    state.commitHex()
                }
            },
    ) {
        val hsv = state.hsv
        drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hsv.hue, 1f, 1f))))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val position = Offset(size.width * hsv.saturation, size.height * (1f - hsv.value))
        drawCircle(Color.Black, 8.dp.toPx(), position, style = Stroke(3.dp.toPx()))
        drawCircle(Color.White, 8.dp.toPx(), position, style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun HueSlider(state: AccentEditorState) {
    val hue = state.hsv.hue
    val hueDesc = stringResource(R.string.hue)
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(10.dp)
                .background(
                    remember { Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) }) },
                    CircleShape,
                ),
        )
        Slider(
            value = hue,
            onValueChange = { state.setHue(it) },
            onValueChangeFinished = { state.commitHex() },
            valueRange = 0f..360f,
            modifier = Modifier.semantics { contentDescription = hueDesc },
            colors = SliderDefaults.colors(activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
        )
    }
}

@Composable
private fun HexInput(state: AccentEditorState) {
    OutlinedTextField(
        value = state.hex,
        onValueChange = { state.onHexChange(it) },
        label = { Text("HEX · #RRGGBB") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        isError = !state.hexValid,
    )
    if (!state.hexValid) {
        Text(
            stringResource(R.string.hex_error),
            color = MaterialTheme.colors.error,
            style = MaterialTheme.typography.caption,
        )
    }
}
