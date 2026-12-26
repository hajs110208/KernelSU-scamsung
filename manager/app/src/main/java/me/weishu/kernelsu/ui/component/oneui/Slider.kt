package me.weishu.kernelsu.ui.component.oneui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    hapticEffect: SliderDefaults.SliderHapticEffect = SliderDefaults.DefaultHapticEffect,
    showKeyPoints: Boolean = false,
    keyPoints: List<Float>? = null,
    magnetThreshold: Float = 0.02f,
) {
    MiuixSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = if (isOneUi) modifier.oneUiSlider(value, valueRange, enabled) else modifier,
        enabled = enabled,
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        height = SliderDefaults.MinHeight,
        hapticEffect = hapticEffect,
        showKeyPoints = showKeyPoints,
        keyPoints = keyPoints,
        magnetThreshold = magnetThreshold,
    )
}

/**
 * Draws a One UI slider in place of the Miuix one, which keeps handling gestures and semantics: a
 * 14dp track with a larger ring as its thumb. Miuix insets the thumb travel by half its height, so
 * the track runs between those insets for the ring to stay under the finger.
 */
@Composable
private fun Modifier.oneUiSlider(value: Float, valueRange: ClosedFloatingPointRange<Float>, enabled: Boolean): Modifier {
    val colors = MiuixTheme.colorScheme
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fraction = animateFloatAsState(
        targetValue = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "oneUiSliderFraction",
    )
    val track = if (enabled) colors.sliderBackground else colors.sliderBackground.copy(alpha = 0.45f)
    val progress = if (enabled) colors.primary else colors.disabledPrimarySlider
    val ring = if (enabled) colors.primary else colors.disabledSecondary
    val thumb = colors.surfaceContainer
    return this
        .layout { measurable, constraints ->
            // Reach past the row margin, so that the track nearly lines up with the title.
            val overhang = 10.dp.roundToPx()
            val placeable = measurable.measure(constraints.offset(horizontal = overhang * 2))
            layout((placeable.width - overhang * 2).coerceAtLeast(0), placeable.height) { placeable.place(-overhang, 0) }
        }
        .drawWithContent {
            val inset = size.height / 2
            val start = Offset(if (isRtl) size.width - inset else inset, inset)
            val end = Offset(size.width - start.x, inset)
            val center = Offset(start.x + (end.x - start.x) * fraction.value, inset)
            val trackWidth = 14.dp.toPx()
            // Round caps add half the track width at both ends.
            val cap = Offset(if (isRtl) -trackWidth / 2 else trackWidth / 2, 0f)
            drawLine(track, start + cap, end - cap, trackWidth, StrokeCap.Round)
            if (fraction.value > 0f) {
                // Ends below the thumb, which hides the cap.
                drawLine(progress, start + cap, center, trackWidth, StrokeCap.Round)
            }
            val ringWidth = 1.75.dp.toPx()
            val radius = 11.dp.toPx()
            drawCircle(thumb, radius, center)
            drawCircle(ring, radius - ringWidth / 2, center, style = Stroke(ringWidth))
        }
}
