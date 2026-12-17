package dev.iris.ssh.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Surface
import androidx.compose.material.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.iris.ssh.core.designsystem.theme.IrisElevation
import dev.iris.ssh.core.designsystem.theme.LocalIrisBarColors

/**
 * M2 顶栏：主色 Surface 延伸到状态栏下方，内部内容再让出 statusBars 高度。
 *
 * 解决 edge-to-edge（Android 15+ 强制）时状态栏区域露出页面白色背景的问题，
 * 让状态栏区域与 TopAppBar 合并为同一块主色。
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun IrisTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val bar = LocalIrisBarColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bar.background,
        contentColor = bar.foreground,
        elevation = IrisElevation.TopAppBar,
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            TopAppBar(
                title = title,
                navigationIcon = navigationIcon,
                actions = actions,
                backgroundColor = Color.Transparent,
                contentColor = bar.foreground,
                elevation = 0.dp,
            )
        }
    }
}
