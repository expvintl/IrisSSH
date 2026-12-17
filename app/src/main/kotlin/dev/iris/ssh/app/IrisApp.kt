package dev.iris.ssh.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.BottomNavigation
import androidx.compose.material.BottomNavigationItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.SnackbarHost
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.TextButton
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import dev.iris.ssh.core.designsystem.theme.LocalIrisBarColors
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import android.graphics.Typeface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.iris.ssh.core.designsystem.theme.IrisElevation
import dev.iris.ssh.core.designsystem.theme.IrisTheme
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.model.KnownHostEntry
import dev.iris.ssh.core.terminal.TerminalPalettes
import dev.iris.ssh.core.ui.IrisTopAppBar
import dev.iris.ssh.feature.connections.ConnectionsScreen
import dev.iris.ssh.feature.hosts.HostEditorScreen
import dev.iris.ssh.feature.identities.IdentitiesScreen
import dev.iris.ssh.feature.identities.IdentityEditorScreen
import dev.iris.ssh.feature.settings.AppSettings
import dev.iris.ssh.feature.settings.SettingsScreen
import dev.iris.ssh.feature.terminal.TerminalScreen
import dev.iris.ssh.feature.terminal.TerminalSessionUi
import dev.iris.ssh.service.session.SessionHandle
import kotlinx.coroutines.launch

@Composable
fun IrisApp(viewModel: IrisViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsState()
    val darkTheme = when (settings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    IrisTheme(darkTheme = darkTheme, accentArgb = settings.accentArgb) {
        SystemBarIconStyle(darkTheme)
        val navController = rememberNavController()
        val home by viewModel.home.collectAsState()
        val hosts = (home as? HomeData.Ready)?.hosts.orEmpty()
        val identities by viewModel.identities.collectAsState()
        val knownHosts by viewModel.knownHosts.collectAsState()
        val sessions = if (home is HomeData.Ready) viewModel.sessions.collectAsState().value else emptyList()
        val activeSessionId by viewModel.activeSessionId.collectAsState()
        val context = LocalContext.current
        val terminalTypeface = remember(settings.terminalFont) { lazy {
            val asset = when (settings.terminalFont) {
                "ibmplex" -> "fonts/IBMPlexMono-Regular.ttf"
                "cascadia" -> "fonts/CascadiaMono-Regular.ttf"
                else -> "fonts/JetBrainsMono-Regular.ttf"
            }
            runCatching { Typeface.createFromAsset(context.assets, asset) }
                .recoverCatching { Typeface.createFromAsset(context.assets, "fonts/IBMPlexMono-Regular.ttf") }
                .getOrDefault(Typeface.MONOSPACE)
        } }
        val versionName = remember(context) {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: ""
        }

        NavHost(navController = navController, startDestination = "main") {
            composable("main") {
                MainShell(
                    viewModel = viewModel,
                    home = home,
                    hosts = hosts,
                    identities = identities,
                    knownHosts = knownHosts,
                    sessions = sessions,
                    settings = settings,
                    versionName = versionName,
                    onAddHost = { navController.navigate("host_edit/new") },
                    onEditHost = { host -> navController.navigate("host_edit/${host.id.value}") },
                    onAddIdentity = { navController.navigate("identity_edit/new") },
                    onEditIdentity = { identity -> navController.navigate("identity_edit/${identity.id.value}") },
                    onOpenTerminal = { navController.navigate("terminal") { launchSingleTop = true } },
                )
            }
            composable("host_edit/{hostId}") { entry ->
                val hostId = entry.arguments?.getString("hostId")
                val original = if (hostId == "new") null else hosts.firstOrNull { it.id.value == hostId }
                ScreenInsets {
                    HostEditorScreen(
                        original = original,
                        hosts = hosts,
                        identities = identities,
                        onSave = { viewModel.saveHost(it); navController.popBackStack() },
                        onDelete = { viewModel.deleteHost(it); navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                        onCreateIdentity = { draft -> viewModel.saveIdentity(draft) },
                    )
                }
            }
            composable("identity_edit/{identityId}") { entry ->
                val identityId = entry.arguments?.getString("identityId")
                val original = if (identityId == "new") null else identities.firstOrNull { it.id.value == identityId }
                ScreenInsets {
                    IdentityEditorScreen(
                        original = original,
                        usageCount = original?.let { id -> hosts.count { it.identityId == id.id } } ?: 0,
                        requireRevealAuth = settings.requireAuthForReveal,
                        onReveal = { identity -> viewModel.revealIdentitySecret(identity) },
                        onSave = { viewModel.saveIdentity(it); navController.popBackStack() },
                        onDelete = { viewModel.deleteIdentity(it); navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable("terminal") {
                ScreenInsets {
                    TerminalScreen(
                        sessions = sessions.map { handle -> handle.toUi() },
                        activeId = activeSessionId,
                        defaultFontSizeSp = settings.fontSizeSp,
                        palette = TerminalPalettes.byId(settings.defaultPaletteId),
                        keepScreenOn = settings.keepScreenOn,
                        typeface = terminalTypeface.value,
                        onSelectSession = { viewModel.selectSession(it) },
                        onDisconnect = { viewModel.closeSession(it) },
                        onRetry = { viewModel.retrySession(it) },
                        onRespondHostKey = { id, accept -> viewModel.respondHostKey(id, accept) },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** edge-to-edge 下根据 App 主题设置状态栏/导航栏图标明暗（顶栏为主色、底栏为 surface）。 */
@Composable
private fun SystemBarIconStyle(darkTheme: Boolean) {
    val view = LocalView.current
    val darkIcons = LocalIrisBarColors.current.foreground == Color.Black
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
}

private fun SessionHandle.toUi(): TerminalSessionUi = TerminalSessionUi(
    id = id,
    title = title,
    hostName = hostName,
    engine = engine,
    state = state,
    prompt = prompt,
    error = error,
)

@Composable
private fun ScreenInsets(background: Color? = null, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background ?: MaterialTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun MainShell(
    viewModel: IrisViewModel,
    home: HomeData,
    hosts: List<HostProfile>,
    identities: List<Identity>,
    knownHosts: List<KnownHostEntry>,
    sessions: List<SessionHandle>,
    settings: AppSettings,
    versionName: String,
    onAddHost: () -> Unit,
    onEditHost: (HostProfile) -> Unit,
    onAddIdentity: () -> Unit,
    onEditIdentity: (Identity) -> Unit,
    onOpenTerminal: () -> Unit,
) {
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val message by viewModel.message.collectAsState()

    LaunchedEffect(message) {
        val text = message
        if (text != null) {
            scaffoldState.snackbarHostState.showSnackbar(text)
            viewModel.clearMessage()
        }
    }

    val tabs: List<Pair<String, ImageVector>> = listOf(
        stringResource(R.string.tab_connections) to Icons.AutoMirrored.Filled.List,
        stringResource(R.string.tab_identities) to Icons.Default.Person,
        stringResource(R.string.tab_settings) to Icons.Default.Settings,
    )
    val pager = rememberPagerState { tabs.size }
    val tab = pager.currentPage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
    ) {
        Scaffold(
            scaffoldState = scaffoldState,
            topBar = {
                IrisTopAppBar(title = { Text(tabs[tab].first) })
            },
            bottomBar = {
                BottomNavigation(
                    backgroundColor = MaterialTheme.colors.surface,
                    contentColor = MaterialTheme.colors.onSurface,
                    elevation = IrisElevation.BottomNavigation,
                ) {
                    tabs.forEachIndexed { index, item ->
                        BottomNavigationItem(
                            selected = tab == index,
                            onClick = { scope.launch { pager.animateScrollToPage(index) } },
                            icon = { Icon(item.second, contentDescription = item.first) },
                            label = { Text(item.first) },
                            selectedContentColor = MaterialTheme.colors.primary,
                            unselectedContentColor = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
            },
            floatingActionButton = {
                if (home is HomeData.Ready) when (tab) {
                    0 -> FloatingActionButton(
                        onClick = onAddHost,
                        backgroundColor = MaterialTheme.colors.secondary,
                        contentColor = MaterialTheme.colors.onSecondary,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_new_connection))
                    }
                    1 -> if (identities.isNotEmpty()) FloatingActionButton(
                        onClick = onAddIdentity,
                        backgroundColor = MaterialTheme.colors.secondary,
                        contentColor = MaterialTheme.colors.onSecondary,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_new_identity))
                    }
                }
            },
            snackbarHost = { SnackbarHost(scaffoldState.snackbarHostState) },
            content = { padding ->
                HorizontalPager(state = pager, modifier = Modifier.padding(padding).fillMaxSize()) { page ->
                    if (home !is HomeData.Ready && page != 2) {
                        Box(Modifier.fillMaxSize()) {
                            if (home is HomeData.Failed) {
                                TextButton(onClick = viewModel::retryLoading, modifier = Modifier.align(Alignment.Center)) {
                                    Text(stringResource(R.string.data_load_failed_retry))
                                }
                            } else {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                        }
                    } else when (page) {
                        0 -> ConnectionsScreen(
                            hosts = hosts,
                            onConnect = { host ->
                                if (viewModel.connect(host)) onOpenTerminal()
                            },
                            onEdit = { host -> if (host == null) onAddHost() else onEditHost(host) },
                            onDelete = { viewModel.deleteHost(it) },
                            activeSessionCount = sessions.size,
                            onOpenTerminal = onOpenTerminal,
                            privacyMode = settings.privacyMode,
                        )
                        1 -> IdentitiesScreen(
                            identities = identities,
                            usage = hosts.mapNotNull { it.identityId?.value }.groupingBy { it }.eachCount(),
                            onAdd = onAddIdentity,
                            onEdit = onEditIdentity,
                            onDelete = { viewModel.deleteIdentity(it) },
                        )
                        else -> SettingsScreen(
                            settings = settings,
                            knownHosts = knownHosts,
                            schemes = TerminalPalettes.infos(),
                            appVersion = versionName,
                            onAccentChange = viewModel::setAccent,
                            onThemeModeChange = { viewModel.setThemeMode(it) },
                            onLanguageChange = { tag ->
                                viewModel.setLanguage(tag)
                                context.findActivity()?.recreate()
                            },
                            onPaletteChange = { viewModel.setDefaultPalette(it) },
                            onFontSizeChange = { viewModel.setFontSize(it) },
                            onFontChange = { viewModel.setTerminalFont(it) },
                            onTerminalTypeChange = { viewModel.setTerminalType(it) },
                            onRequireAuthChange = { viewModel.setRequireAuthForReveal(it) },
                            onPrivacyModeChange = viewModel::setPrivacyMode,
                            onKeepScreenOnChange = viewModel::setKeepScreenOn,
                            onDeleteKnownHost = { viewModel.deleteKnownHost(it) },
                        )
                    }
                }
            },
        )
    }
}
