package me.weishu.kernelsu.ui.component.oneui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference as MiuixDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as MiuixSwitchPreference

@Composable
fun SwitchPreference(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    enabled: Boolean = true,
) {
    if (!isOneUi) {
        MiuixSwitchPreference(
            checked = checked,
            onCheckedChange = onCheckedChange,
            title = title,
            modifier = modifier,
            summary = summary,
            startAction = startAction,
            insideMargin = insideMargin,
            enabled = enabled,
        )
        return
    }
    BasicComponent(
        modifier = modifier.oneUiRowDivider(),
        title = title,
        summary = summary,
        startAction = startAction,
        endActions = { Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled) },
        insideMargin = insideMargin,
        onClick = { onCheckedChange(!checked) },
        role = Role.Switch,
        enabled = enabled,
    )
}

/** One UI rows navigate without a trailing chevron. */
@Composable
fun ArrowPreference(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    startAction: @Composable (() -> Unit)? = null,
    endActions: @Composable (RowScope.() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    onClick: (() -> Unit)? = null,
    holdDownState: Boolean = false,
    enabled: Boolean = true,
) {
    if (isOneUi) {
        BasicComponent(
            modifier = modifier.oneUiRowDivider(),
            title = title,
            titleColor = titleColor,
            summary = summary,
            summaryColor = summaryColor,
            startAction = startAction,
            endActions = endActions,
            bottomAction = bottomAction,
            insideMargin = insideMargin,
            onClick = onClick,
            holdDownState = holdDownState,
            enabled = enabled,
        )
    } else if (endActions != null) {
        MiuixArrowPreference(
            title = title,
            modifier = modifier,
            titleColor = titleColor,
            summary = summary,
            summaryColor = summaryColor,
            startAction = startAction,
            endActions = endActions,
            bottomAction = bottomAction,
            insideMargin = insideMargin,
            onClick = onClick,
            holdDownState = holdDownState,
            enabled = enabled,
        )
    } else {
        // Miuix reserves space for any endActions other than its own default.
        MiuixArrowPreference(
            title = title,
            modifier = modifier,
            titleColor = titleColor,
            summary = summary,
            summaryColor = summaryColor,
            startAction = startAction,
            bottomAction = bottomAction,
            insideMargin = insideMargin,
            onClick = onClick,
            holdDownState = holdDownState,
            enabled = enabled,
        )
    }
}

/** One UI shows the selected value in the accent color below the title. */
@Composable
fun GlassDropdownPreference(
    onSelectedIndexChange: (Int) -> Unit,
    items: List<String>,
    selectedIndex: Int,
    title: String,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    summary: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    sizing: GlassPopupSizing = GlassPopupSizing(),
) {
    if (!isOneUi) {
        MiuixDropdownPreference(
            onSelectedIndexChange = onSelectedIndexChange,
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            backdrop = backdrop,
            modifier = modifier,
            enabled = enabled,
            summary = summary,
            startAction = startAction,
            insideMargin = insideMargin,
            sizing = sizing,
        )
        return
    }
    MiuixDropdownPreference(
        onSelectedIndexChange = onSelectedIndexChange,
        items = items,
        selectedIndex = selectedIndex,
        title = title,
        backdrop = backdrop,
        modifier = modifier.oneUiRowDivider(),
        enabled = enabled,
        showValue = false,
        summary = items.getOrNull(selectedIndex),
        summaryColor = BasicComponentDefaults.summaryColor(color = MiuixTheme.colorScheme.primary),
        startAction = startAction,
        bottomAction = summary?.let {
            {
                Text(
                    text = it,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        },
        insideMargin = insideMargin,
        sizing = sizing,
    )
}

/** Hairline above every row except the first one in its container. */
@Composable
private fun Modifier.oneUiRowDivider(): Modifier {
    val color = MiuixTheme.colorScheme.dividerLine
    var visible by remember { mutableStateOf(false) }
    return this
        .onPlaced { visible = it.positionInParent().y > 0.5f }
        .drawWithContent {
            drawContent()
            if (visible) {
                val inset = 16.dp.toPx()
                val stroke = 1.dp.toPx()
                drawLine(color, Offset(inset, stroke / 2), Offset(size.width - inset, stroke / 2), stroke)
            }
        }
}
