package me.weishu.kernelsu.ui.component.oneui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (isOneUi) {
        OneUiSwitch(checked, onCheckedChange, modifier, enabled)
    } else {
        MiuixSwitch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
    }
}

/** Compact track with a thumb that almost fills it. */
@Composable
private fun OneUiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
) {
    val colors = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val position by animateFloatAsState(if (checked) 1f else 0f, tween(200), label = "oneUiSwitchThumb")
    val track by animateColorAsState(
        when {
            checked && enabled -> colors.primary
            checked -> colors.disabledPrimary
            enabled -> colors.secondary
            else -> colors.disabledSecondary
        },
        tween(200),
        label = "oneUiSwitchTrack",
    )
    val thumb = when {
        enabled -> colors.onPrimary
        checked -> colors.disabledOnPrimary
        else -> colors.disabledOnSecondary
    }
    Canvas(
        modifier
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    haptic.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onCheckedChange(it)
                },
            )
            .wrapContentSize()
            .size(width = 32.dp, height = 20.dp),
    ) {
        drawRoundRect(color = track, cornerRadius = CornerRadius(size.height / 2))
        val radius = size.height / 2 - 2.dp.toPx()
        val travel = size.width - size.height
        val fraction = if (isRtl) 1f - position else position
        drawCircle(color = thumb, radius = radius, center = Offset(size.height / 2 + travel * fraction, size.height / 2))
    }
}
