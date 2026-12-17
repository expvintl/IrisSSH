package dev.iris.ssh.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Shapes
import androidx.compose.ui.unit.dp

/** M2 形状：卡片/按钮/输入框 4dp；底部弹层 8dp 顶角由组件单独指定。 */
val IrisShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
)

object IrisCorner {
    val Default = 4.dp
    val BottomSheetTop = 8.dp
    val Fab = 16.dp
    val Chip = 16.dp
}

