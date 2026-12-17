package dev.iris.ssh.feature.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.RadioButton
import androidx.compose.material.Slider
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.iris.ssh.app.AppLocale
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.KnownHostEntry
import dev.iris.ssh.core.model.TerminalPaletteInfo
import dev.iris.ssh.core.terminal.TerminalTypes
import dev.iris.ssh.core.ui.IrisExposedDropdownField
import kotlin.math.roundToInt

/** 设置快照（由上层 App 持久化）。 */
data class AppSettings(
    val themeMode: String = "system",
    val defaultPaletteId: String = "solarized-dark",
    val fontSizeSp: Float = 13f,
    val requireAuthForReveal: Boolean = true,
    val terminalFont: String = "jetbrains",
    val accentArgb: Int? = null,
    val terminalType: String = TerminalTypes.DEFAULT,
    val privacyMode: Boolean = false,
    val keepScreenOn: Boolean = true,
    val language: String = AppLocale.SYSTEM,
)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    knownHosts: List<KnownHostEntry>,
    schemes: List<TerminalPaletteInfo>,
    appVersion: String,
    onThemeModeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onAccentChange: (Int?) -> Unit,
    onPaletteChange: (String) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onFontChange: (String) -> Unit,
    onTerminalTypeChange: (String) -> Unit,
    onRequireAuthChange: (Boolean) -> Unit,
    onPrivacyModeChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onDeleteKnownHost: (KnownHostEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var paletteMenuOpen by remember { mutableStateOf(false) }
    var languageMenuOpen by remember { mutableStateOf(false) }
    var fontMenuOpen by remember { mutableStateOf(false) }
    var terminalTypeMenuOpen by remember { mutableStateOf(false) }
    var fontSizeDraft by remember(settings.fontSizeSp) { mutableFloatStateOf(settings.fontSizeSp) }
    var showLicenses by remember { mutableStateOf(false) }
    val currentScheme = schemes.firstOrNull { it.id == settings.defaultPaletteId }
    val currentSchemeName = if (currentScheme?.id == "high-contrast") {
        stringResource(R.string.palette_high_contrast)
    } else {
        currentScheme?.name ?: settings.defaultPaletteId
    }
    val currentFont = FONT_OPTIONS.firstOrNull { it.first == settings.terminalFont }?.second ?: "JetBrains Mono"
    val currentTerminalType = if (settings.terminalType == TerminalTypes.DEFAULT) {
        stringResource(R.string.term_recommended)
    } else {
        settings.terminalType
    }
    val currentLanguageName = if (settings.language == AppLocale.SYSTEM) {
        stringResource(R.string.follow_system)
    } else {
        AppLocale.LANGUAGES.firstOrNull { it.tag == settings.language }?.nativeName
            ?: stringResource(R.string.follow_system)
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text(stringResource(R.string.licenses_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = LICENSES_TEXT,
                        style = MaterialTheme.typography.body2,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // ── 外观：主题、语言、强调色 ──────────────────────────────
        item { SectionTitle(stringResource(R.string.appearance_section)) }
        item {
            SettingsCard {
                Column {
                    Text(
                        text = stringResource(R.string.theme_label),
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                    ThemeRow(stringResource(R.string.follow_system), "system", settings.themeMode, onThemeModeChange)
                    ThemeRow(stringResource(R.string.theme_light), "light", settings.themeMode, onThemeModeChange)
                    ThemeRow(stringResource(R.string.theme_dark), "dark", settings.themeMode, onThemeModeChange)
                    SettingsDivider()
                    IrisExposedDropdownField(
                        label = stringResource(R.string.language_label),
                        value = currentLanguageName,
                        expanded = languageMenuOpen,
                        onExpandedChange = { languageMenuOpen = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        DropdownMenuItem(onClick = { onLanguageChange(AppLocale.SYSTEM); languageMenuOpen = false }) {
                            Text(stringResource(R.string.follow_system))
                        }
                        AppLocale.LANGUAGES.forEach { language ->
                            DropdownMenuItem(onClick = { onLanguageChange(language.tag); languageMenuOpen = false }) {
                                Text(language.nativeName)
                            }
                        }
                    }
                    SettingsDivider()
                    AccentPicker(settings.accentArgb, onAccentChange)
                }
            }
        }

        // ── 终端外观：配色、字号、字体、TERM ──────────────────────
        item { SectionTitle(stringResource(R.string.terminal_appearance_section)) }
        item {
            SettingsCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    IrisExposedDropdownField(
                        label = stringResource(R.string.palette_scheme),
                        value = currentSchemeName,
                        expanded = paletteMenuOpen,
                        onExpandedChange = { paletteMenuOpen = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        schemes.forEach { scheme ->
                            DropdownMenuItem(onClick = { onPaletteChange(scheme.id); paletteMenuOpen = false }) {
                                Text(if (scheme.id == "high-contrast") stringResource(R.string.palette_high_contrast) else scheme.name)
                            }
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.font_size_value, fontSizeDraft.roundToInt()),
                            style = MaterialTheme.typography.body2,
                        )
                        Slider(
                            value = fontSizeDraft,
                            onValueChange = { value -> fontSizeDraft = value },
                            onValueChangeFinished = { onFontSizeChange(fontSizeDraft.roundToInt().toFloat()) },
                            valueRange = 5f..24f,
                            steps = 18,
                        )
                    }
                    IrisExposedDropdownField(
                        label = stringResource(R.string.terminal_font),
                        value = currentFont,
                        expanded = fontMenuOpen,
                        onExpandedChange = { fontMenuOpen = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FONT_OPTIONS.forEach { (id, label) ->
                            DropdownMenuItem(onClick = { onFontChange(id); fontMenuOpen = false }) {
                                Text(label)
                            }
                        }
                    }
                    IrisExposedDropdownField(
                        label = stringResource(R.string.terminal_type_term),
                        value = currentTerminalType,
                        expanded = terminalTypeMenuOpen,
                        onExpandedChange = { terminalTypeMenuOpen = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TerminalTypes.options.forEach { (id, label) ->
                            DropdownMenuItem(onClick = { onTerminalTypeChange(id); terminalTypeMenuOpen = false }) {
                                Text(if (id == TerminalTypes.DEFAULT) stringResource(R.string.term_recommended) else label)
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.terminal_appearance_desc),
                        style = MaterialTheme.typography.caption,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }

        // ── 后台与显示：屏幕常亮、电池优化 ────────────────────────
        item { SectionTitle(stringResource(R.string.background_display_section)) }
        item {
            SettingsCard {
                Column {
                    SwitchSettingRow(
                        title = stringResource(R.string.keep_screen_on),
                        description = stringResource(R.string.keep_screen_on_desc),
                        checked = settings.keepScreenOn,
                        onCheckedChange = onKeepScreenOnChange,
                    )
                    SettingsDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.battery_optimization), style = MaterialTheme.typography.body1)
                            Text(
                                stringResource(R.string.battery_optimization_desc),
                                style = MaterialTheme.typography.caption,
                                color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        BatteryOptimizationButton()
                    }
                }
            }
        }

        // ── 安全：隐私模式、查看凭据验证 ──────────────────────────
        item { SectionTitle(stringResource(R.string.security_section)) }
        item {
            SettingsCard {
                Column {
                    SwitchSettingRow(
                        title = stringResource(R.string.privacy_mode),
                        description = stringResource(R.string.privacy_mode_desc),
                        checked = settings.privacyMode,
                        onCheckedChange = onPrivacyModeChange,
                    )
                    SettingsDivider()
                    SwitchSettingRow(
                        title = stringResource(R.string.auth_reveal),
                        description = stringResource(R.string.auth_reveal_desc),
                        checked = settings.requireAuthForReveal,
                        onCheckedChange = onRequireAuthChange,
                    )
                }
            }
        }

        // ── 已知主机密钥 ──────────────────────────────────────────
        item { SectionTitle(stringResource(R.string.known_hosts_count, knownHosts.size)) }
        item { KnownHostsCard(knownHosts, onDeleteKnownHost) }

        // ── 关于 ──────────────────────────────────────────────────
        item { SectionTitle(stringResource(R.string.about_section)) }
        item {
            SettingsCard {
                Column {
                    Text("IrisSSH $appVersion", style = MaterialTheme.typography.subtitle1)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(R.string.about_desc),
                        style = MaterialTheme.typography.caption,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                    )
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLicenses = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.licenses_title),
                            style = MaterialTheme.typography.body1,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.action_view),
                            style = MaterialTheme.typography.button,
                            color = MaterialTheme.colors.primary,
                        )
                    }
                }
            }
        }
    }
}

// 只提供随包内置的等宽字体：部分设备的系统 monospace 会被厂商主题替换为比例字体，
// 导致 libvterm 的等宽单元格与字形对不齐（字形开裂/间距异常）。
private val FONT_OPTIONS = listOf(
    "jetbrains" to "JetBrains Mono",
    "ibmplex" to "IBM Plex Mono",
    "cascadia" to "Cascadia Mono",
)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.subtitle2,
        color = MaterialTheme.colors.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        elevation = 1.dp,
    ) {
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    Divider(
        modifier = Modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colors.onSurface.copy(alpha = 0.12f),
    )
}

@Composable
private fun ThemeRow(label: String, value: String, current: String, onChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(value) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = current == value, onClick = null)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.body1)
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.body1)
            Text(
                description,
                style = MaterialTheme.typography.caption,
                color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun KnownHostsCard(entries: List<KnownHostEntry>, onDelete: (KnownHostEntry) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        elevation = 1.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.known_hosts_empty),
                    style = MaterialTheme.typography.body2,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                entries.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${entry.host}:${entry.port} · ${entry.keyType}",
                                style = MaterialTheme.typography.body1,
                                maxLines = 1,
                            )
                            Text(
                                text = entry.fingerprint,
                                style = MaterialTheme.typography.caption,
                                color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                            )
                        }
                        IconButton(onClick = { onDelete(entry) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete_trusted_host_key))
                        }
                    }
                    if (index != entries.lastIndex) {
                        Divider(color = MaterialTheme.colors.onSurface.copy(alpha = 0.12f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryOptimizationButton() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var ignoring by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ignoring = isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (ignoring) {
        Text(
            text = stringResource(R.string.battery_whitelisted),
            style = MaterialTheme.typography.button,
            color = MaterialTheme.colors.primary,
        )
    } else {
        TextButton(onClick = { requestIgnoreBatteryOptimization(context) }) {
            Text(stringResource(R.string.action_enable))
        }
    }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return power.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
private fun requestIgnoreBatteryOptimization(context: Context) {
    if (isIgnoringBatteryOptimizations(context)) return
    val direct = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        "package:${context.packageName}".toUri(),
    )
    val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    val launched = runCatching { context.startActivity(direct) }.isSuccess ||
        runCatching { context.startActivity(fallback) }.isSuccess
    if (!launched) {
        // 某些 ROM 没有上述设置页，退回到应用详情页由用户手动设置。
        val details = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
        runCatching { context.startActivity(details) }
    }
}

private const val LICENSES_TEXT = """IrisSSH uses the following open source components:

• ConnectBot termlib 0.4.0 — Apache License 2.0
  Terminal rendering component (JNI).
• libvterm — MIT License (Paul Evans)
  Terminal emulation core bundled with termlib.
• ConnectBot sshlib 0.6.15 — Apache License 2.0
  SSH transport, authentication, channels, and port forwarding.
• SQLCipher for Android 4.22.0 — BSD-style License (Zetetic LLC)
  Local database encryption.
• AndroidX / Jetpack Compose / Material Components — Apache License 2.0
  UI and lifecycle components (Material 2 UI).
• Room 2.8.5 — Apache License 2.0
• Kotlin, kotlinx.coroutines — Apache License 2.0
• Ktor, Tink — Apache License 2.0
• SLF4J — MIT License
• BouncyCastle (bcprov-jdk18on) 1.87 — MIT-style License
• JetBrains Mono — SIL Open Font License 1.1
• IBM Plex Mono — SIL Open Font License 1.1
• Cascadia Mono — SIL Open Font License 1.1

All components are copyrighted by their respective authors. See each project's official repository for the full license text.
"""
