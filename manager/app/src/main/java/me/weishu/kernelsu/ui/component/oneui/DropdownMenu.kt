package me.weishu.kernelsu.ui.component.oneui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassPopupItem as MiuixPopupItem

private val MenuShape = RoundedCornerShape(26.dp)

/** Room around the menu for its shadow, which the popup window would otherwise clip. */
private val ShadowPadding = 24.dp

/** Menu that covers its anchor row, aligned with the start edge of the card. */
@Composable
internal fun OneUiDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    OneUiPopupMenu(expanded, onDismissRequest) {
        items.forEachIndexed { index, item ->
            OneUiMenuItem(text = item, selected = index == selectedIndex, onClick = { onSelect(index) })
        }
    }
}

/** Toolbar button whose menu opens over it, aligned with its end edge. */
@Composable
internal fun OneUiMenuButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier,
    tint: Color,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val dismiss = remember { { expanded = false } }
    Box(modifier) {
        GlassIconButton(onClick = { expanded = true }) {
            Icon(icon, contentDescription, Modifier.size(28.dp), tint = tint)
        }
        OneUiPopupMenu(expanded, dismiss, alignEnd = true) { content(dismiss) }
    }
}

/** False while the menu fades out, when it must not take another tap. */
private val LocalMenuActive = compositionLocalOf { true }

@Composable
private fun OneUiPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    alignEnd: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = expanded
    if (!visible.currentState && !visible.targetState) return

    val density = LocalDensity.current
    val shadowPadding = with(density) { ShadowPadding.roundToPx() }
    val maxHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() * 0.7f }.coerceAtMost(480.dp)
    Popup(
        popupPositionProvider = remember(shadowPadding, alignEnd) { OverAnchorPositionProvider(shadowPadding, alignEnd) },
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = expanded, clippingEnabled = false),
    ) {
        val transition = rememberTransition(visible, label = "oneUiMenu")
        val progress by transition.animateFloat({ tween(if (targetState) 200 else 120) }, label = "oneUiMenuProgress") {
            if (it) 1f else 0f
        }
        val colors = MiuixTheme.colorScheme
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Column(
            modifier = Modifier
                .graphicsLayer {
                    alpha = progress
                    scaleX = 0.9f + 0.1f * progress
                    scaleY = 0.9f + 0.1f * progress
                    transformOrigin = TransformOrigin(if (isRtl != alignEnd) 1f else 0f, 0f)
                }
                .padding(ShadowPadding)
                .shadow(8.dp, MenuShape)
                .background(if (isInDarkTheme()) colors.surfaceContainerHigh else colors.surfaceContainer)
                .widthIn(min = 212.dp, max = 320.dp)
                .width(IntrinsicSize.Max)
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 7.dp),
        ) {
            CompositionLocalProvider(LocalMenuActive provides expanded) { content() }
        }
    }
}

/** A choice when [selected] is set, a plain action otherwise. */
@Composable
internal fun OneUiMenuItem(text: String, selected: Boolean?, onClick: () -> Unit) {
    val color = if (selected == true) oneUiValueColor() else MiuixTheme.colorScheme.onSurface
    val active = LocalMenuActive.current
    val action = if (selected == null) {
        Modifier.clickable(enabled = active, role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected = selected, enabled = active, role = Role.RadioButton, onClick = onClick)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(action)
            .heightIn(min = 45.dp)
            .padding(horizontal = 25.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = color,
            fontSize = 17.sp,
            fontWeight = if (selected == true) FontWeight.Bold else FontWeight.Normal,
        )
        if (selected != null) {
            // Always takes its space, so that toggling items does not resize an open menu.
            Icon(
                imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 16.dp)
                    .size(20.dp),
                tint = if (selected) color else Color.Transparent,
            )
        }
    }
}

@Composable
fun GlassPopupItem(text: String, onClick: () -> Unit, selected: Boolean? = null) {
    if (isOneUi) {
        OneUiMenuItem(text, selected, onClick)
    } else {
        MiuixPopupItem(text = text, onClick = onClick, selected = selected == true)
    }
}

/** Places the menu, minus its shadow padding, on a top corner of the anchor and inside the window. */
private class OverAnchorPositionProvider(private val shadowPadding: Int, private val alignEnd: Boolean) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = if ((layoutDirection == LayoutDirection.Rtl) == alignEnd) {
            anchorBounds.left - shadowPadding
        } else {
            anchorBounds.right - popupContentSize.width + shadowPadding
        }
        // Only the menu itself has to fit, its shadow may be cut off.
        val rightmost = (windowSize.width - popupContentSize.width + shadowPadding).coerceAtLeast(-shadowPadding)
        val lowest = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x.coerceIn(-shadowPadding, rightmost), (anchorBounds.top - shadowPadding).coerceIn(0, lowest))
    }
}
