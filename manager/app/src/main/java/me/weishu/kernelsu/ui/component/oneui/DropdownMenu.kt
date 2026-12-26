package me.weishu.kernelsu.ui.component.oneui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = expanded
    if (!visible.currentState && !visible.targetState) return

    val density = LocalDensity.current
    val shadowPadding = with(density) { ShadowPadding.roundToPx() }
    val maxHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() * 0.7f }.coerceAtMost(480.dp)
    Popup(
        popupPositionProvider = remember(shadowPadding) { OverAnchorPositionProvider(shadowPadding) },
        onDismissRequest = onDismissRequest,
        // While fading out, the menu must not take another tap.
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
                    transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, 0f)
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
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val color = if (selected) oneUiValueColor() else colors.onSurface
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected,
                            enabled = expanded,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        )
                        .heightIn(min = 45.dp)
                        .padding(horizontal = 25.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item,
                        modifier = Modifier.weight(1f),
                        color = color,
                        fontSize = 17.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                    if (selected) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 16.dp)
                                .size(20.dp),
                            tint = color,
                        )
                    }
                }
            }
        }
    }
}

/** Places the menu, minus its shadow padding, on the anchor's top start corner and inside the window. */
private class OverAnchorPositionProvider(private val shadowPadding: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) {
            anchorBounds.left - shadowPadding
        } else {
            anchorBounds.right - popupContentSize.width + shadowPadding
        }
        val lowest = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, (anchorBounds.top - shadowPadding).coerceIn(0, lowest))
    }
}
