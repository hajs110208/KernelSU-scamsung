package me.weishu.kernelsu.ui.component.oneui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.glass.GlassIconButton as MiuixGlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar as MiuixGlassTopAppBar

private val ToolbarHeight = 56.dp
private val ExpandedExtraHeight = 148.dp
private val MinWindowHeightToExpand = 480.dp

/** @param isContentScrolled page-overlap state, or `null` to derive it from [scrollBehavior]. */
@Composable
fun GlassTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    isContentScrolled: Boolean? = null,
    expandable: Boolean = true,
    progressiveBlur: Boolean = false,
    backdrop: Backdrop? = null,
    scrollBehavior: ScrollBehavior? = null,
    defaultWindowInsetsPadding: Boolean = true,
    titleAlpha: () -> Float = { 1f },
    backgroundAlpha: () -> Float = { 1f },
    centerObstructionStart: Dp = Dp.Unspecified,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    when {
        isOneUi -> OneUiTopAppBar(
            title = title,
            modifier = modifier,
            contentModifier = contentModifier,
            expandable = expandable,
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            titleAlpha = titleAlpha,
            backgroundAlpha = backgroundAlpha,
            centerObstructionStart = centerObstructionStart,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )

        isContentScrolled == null -> MiuixGlassTopAppBar(
            title = title,
            modifier = modifier,
            contentModifier = contentModifier,
            expandable = expandable,
            progressiveBlur = progressiveBlur,
            backdrop = backdrop,
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            titleAlpha = titleAlpha,
            backgroundAlpha = backgroundAlpha,
            centerObstructionStart = centerObstructionStart,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )

        else -> MiuixGlassTopAppBar(
            title = title,
            isContentScrolled = isContentScrolled,
            modifier = modifier,
            contentModifier = contentModifier,
            expandable = expandable,
            progressiveBlur = progressiveBlur,
            backdrop = backdrop,
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            titleAlpha = titleAlpha,
            backgroundAlpha = backgroundAlpha,
            centerObstructionStart = centerObstructionStart,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}

private val OneUiIconButtonSize = 48.dp

internal val glassIconButtonSize: Dp
    @Composable @ReadOnlyComposable
    get() = if (isOneUi) OneUiIconButtonSize else GlassTopAppBarDefaults.ButtonSize

/** One UI toolbar buttons are opaque circles that always float above the page. */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    content: @Composable () -> Unit,
) {
    if (isOneUi) {
        val colors = MiuixTheme.colorScheme
        MiuixGlassIconButton(
            onClick = onClick,
            modifier = modifier,
            size = OneUiIconButtonSize,
            // Black pages hide the shadow, so the button needs to be brighter than the cards there.
            fill = if (isInDarkTheme()) colors.surfaceContainerHigh else colors.surfaceContainer,
            stroke = null,
            content = content,
        )
    } else {
        MiuixGlassIconButton(onClick = onClick, modifier = modifier, backdrop = backdrop, content = content)
    }
}

/**
 * Tall header with a centered title above the toolbar row. Scrolling folds the title away and leaves
 * only the floating buttons, with the page fading out below them. Bars that cannot expand keep a
 * start-aligned title in the toolbar.
 */
@Composable
private fun OneUiTopAppBar(
    title: String,
    modifier: Modifier,
    contentModifier: Modifier,
    expandable: Boolean,
    scrollBehavior: ScrollBehavior?,
    defaultWindowInsetsPadding: Boolean,
    titleAlpha: () -> Float,
    backgroundAlpha: () -> Float,
    centerObstructionStart: Dp,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    bottomContent: @Composable () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val state = scrollBehavior?.state
    val canExpand = expandable && state != null && windowHeight >= MinWindowHeightToExpand
    val extraHeight = if (canExpand) with(density) { ExpandedExtraHeight.toPx() } else 0f

    SideEffect {
        if (state != null && state.heightOffsetLimit != -extraHeight) {
            state.heightOffsetLimit = -extraHeight
            // The limit changes on resize or UI mode switches. A list that is already scrolled
            // belongs under a collapsed bar; otherwise just clamp the offset to the new limit.
            state.heightOffset = if (state.contentOffset < -1f) -extraHeight else state.heightOffset
        }
    }

    // Read in layout and draw only, so scrolling does not recompose the bar.
    val collapsed: () -> Float = {
        if (extraHeight == 0f) 1f else (-(state?.heightOffset ?: 0f) / extraHeight).coerceIn(0f, 1f)
    }

    val insets = if (defaultWindowInsetsPadding) {
        Modifier.windowInsetsPadding(
            WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal)
        )
    } else {
        Modifier
    }
    val fade = remember(colors.surface, canExpand) {
        val surface = colors.surface
        if (canExpand) {
            Brush.verticalGradient(0f to surface.copy(alpha = 0.9f), 0.4f to surface.copy(alpha = 0.6f), 1f to surface.copy(alpha = 0f))
        } else {
            // The title stays on screen here and has to remain legible over the page.
            Brush.verticalGradient(0f to surface, 0.8f to surface.copy(alpha = 0.94f), 1f to surface.copy(alpha = 0f))
        }
    }
    Box(
        modifier
            .drawBehind { drawRect(fade, alpha = backgroundAlpha().coerceIn(0f, 1f)) }
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Layout(
            modifier = contentModifier
                .then(insets)
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
            content = {
                Box(Modifier.padding(start = 12.dp)) { navigationIcon() }
                Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
                Text(
                    text = title,
                    modifier = Modifier.graphicsLayer {
                        alpha = if (canExpand) 0f else titleAlpha()
                    },
                    color = colors.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    modifier = Modifier.graphicsLayer {
                        alpha = (1f - collapsed() * 2f).coerceIn(0f, 1f) * titleAlpha()
                    },
                    color = colors.onSurface,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Box { bottomContent() }
            },
        ) { (navMeasurable, actionsMeasurable, titleMeasurable, largeTitleMeasurable, bottomMeasurable), constraints ->
            val width = constraints.maxWidth
            val toolbar = ToolbarHeight.roundToPx()
            val loose = Constraints(maxWidth = width)
            val nav = navMeasurable.measure(loose)
            val end = actionsMeasurable.measure(loose)
            val bottom = bottomMeasurable.measure(loose)

            // The slots always include their 12dp padding, so compare against it to detect empty ones.
            val slotPadding = 12.dp.roundToPx()
            val titleX = if (nav.width > slotPadding) nav.width + slotPadding else 24.dp.roundToPx()
            val titleEnd = if (centerObstructionStart != Dp.Unspecified) {
                minOf(width - end.width, centerObstructionStart.roundToPx())
            } else {
                width - end.width
            }
            val small = titleMeasurable.measure(
                Constraints(maxWidth = (titleEnd - titleX - slotPadding).coerceAtLeast(0))
            )
            val large = largeTitleMeasurable.measure(
                Constraints(maxWidth = (width - 48.dp.roundToPx()).coerceAtLeast(0))
            )

            val header = (extraHeight * (1f - collapsed())).roundToInt()
            layout(width, header + toolbar + bottom.height) {
                fun centerInToolbar(height: Int) = header + (toolbar - height) / 2
                if (header > 0) {
                    // Centered over the whole expanded bar, then lifted with it while folding.
                    val y = (header + toolbar / 2 - large.height) / 2
                    large.placeRelative((width - large.width) / 2, y)
                }
                nav.placeRelative(0, centerInToolbar(nav.height))
                small.placeRelative(titleX, centerInToolbar(small.height))
                end.placeRelative(width - end.width, centerInToolbar(end.height))
                bottom.placeRelative(0, header + toolbar)
            }
        }
    }
}
