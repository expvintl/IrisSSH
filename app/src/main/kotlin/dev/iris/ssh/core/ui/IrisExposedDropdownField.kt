package dev.iris.ssh.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.ExposedDropdownMenuBox
import androidx.compose.material.ExposedDropdownMenuDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Material 2 原生 Exposed dropdown menu：只读输入框 + 右侧下拉箭头，
 * 点击后在输入框下方以同宽弹出菜单。
 *
 * @param label 输入框标签
 * @param value 当前展示文本
 * @param expanded 菜单是否展开
 * @param onExpandedChange 展开状态变化回调
 * @param modifier 外层 [ExposedDropdownMenuBox] 的 modifier（通常传 `fillMaxWidth()`）
 * @param menuContent 菜单项（使用 `DropdownMenuItem`）
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun IrisExposedDropdownField(
    label: String,
    value: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    menuContent: @Composable ColumnScope.() -> Unit,
) {
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier,
    ) {
        TextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.textFieldColors(),
            modifier = Modifier.exposedDropdownSize(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            content = menuContent,
        )
    }
}
