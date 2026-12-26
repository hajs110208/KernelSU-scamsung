package me.weishu.kernelsu.ui.component.oneui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

/*
 * The composables in this package are drop-in replacements for their Miuix namesakes: they forward
 * to Miuix unless the current UI mode is One UI, so the shared `*Miuix` screens only swap imports.
 */

internal val isOneUi: Boolean
    @Composable @ReadOnlyComposable
    get() = LocalUiMode.current == UiMode.OneUi

private val OneUiCardRadius = 26.dp

private val defaultCardRadius: Dp
    @Composable @ReadOnlyComposable
    get() = if (isOneUi) OneUiCardRadius else CardDefaults.CornerRadius

@Composable
fun Card(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = defaultCardRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
        content = content,
    )
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = defaultCardRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    showIndication: Boolean = false,
    holdDownState: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
        // One UI only highlights a pressed card; it never tilts or sinks.
        pressFeedbackType = if (isOneUi) PressFeedbackType.None else pressFeedbackType,
        showIndication = showIndication,
        holdDownState = holdDownState,
        onClick = onClick,
        onLongPress = onLongPress,
        content = content,
    )
}
