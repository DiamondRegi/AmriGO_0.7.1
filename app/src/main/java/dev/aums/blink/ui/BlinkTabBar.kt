package dev.aums.blink.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import kotlinx.coroutines.launch

/** Expanded floating tab-bar height; also used to reserve list clearance. */
internal val BlinkTabBarHeight: Dp = 64.dp

/** Gap between the floating tab bar and the navigation-bar inset. */
internal val BlinkTabBarBottomGap: Dp = 12.dp

/**
 * Extra bottom clearance for scrollable tab content so its last item can
 * always scroll above the floating pill. Real navigation-bar inset is added
 * by [dev.aums.blink.ui.BlinkApp].
 */
internal val BlinkTabBarBottomClearance: Dp =
    BlinkTabBarHeight + BlinkTabBarBottomGap + 16.dp

/** Bottom padding each tab's scroll container adds below its own last item. */
internal val LocalBlinkTabBarBottomInset = compositionLocalOf { 0.dp }

/** True only for the tab page currently selected. Gates BackHandlers and similar. */
internal val LocalBlinkTabActive = compositionLocalOf { true }

/**
 * Pure scroll-direction state for shrinking the tab bar while content is
 * scrolled down and restoring it when the user scrolls back up or switches
 * tabs. Kept Android-free so the threshold behaviour is unit tested.
 */
internal class TabBarShrinkState(private val thresholdPx: Float) {
    var compact: Boolean = false
        private set

    private var accumulated = 0f

    /** Feed a vertical scroll delta (positive = content moving down) and return compact state. */
    fun onVerticalScroll(deltaPx: Float): Boolean {
        if (deltaPx == 0f) return compact
        accumulated = if (accumulated * deltaPx < 0f) deltaPx else accumulated + deltaPx
        if (!compact && accumulated >= thresholdPx) {
            compact = true
            accumulated = 0f
        } else if (compact && accumulated <= -thresholdPx) {
            compact = false
            accumulated = 0f
        }
        return compact
    }

    fun reset() {
        compact = false
        accumulated = 0f
    }
}

@Composable
internal fun BlinkTabBar(
    selected: BlinkTab,
    compact: Boolean,
    onSelect: (BlinkTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barMotion = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 520f,
    )
    val sideMargin by animateDpAsState(
        targetValue = if (compact) 32.dp else 20.dp,
        animationSpec = barMotion,
        label = "tabBarSideMargin",
    )
    val barHeight by animateDpAsState(
        targetValue = if (compact) 52.dp else BlinkTabBarHeight,
        animationSpec = barMotion,
        label = "tabBarHeight",
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (compact) 6.dp else 10.dp,
        animationSpec = barMotion,
        label = "tabBarShadow",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = sideMargin,
                end = sideMargin,
                bottom = BlinkTabBarBottomGap,
            ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
            shape = RoundedCornerShape(50),
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
            tonalElevation = 0.dp,
            shadowElevation = shadowElevation,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BlinkTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    val weight by animateFloatAsState(
                        targetValue = if (isSelected) tab.selectedWeight else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = 420f,
                        ),
                        label = "tabWeight-${tab.name}",
                    )
                    BlinkTabItem(
                        tab = tab,
                        selected = isSelected,
                        compact = compact,
                        onClick = { onSelect(tab) },
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun BlinkTabItem(
    tab: BlinkTab,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pulse = remember { Animatable(1f) }

    val background by animateColorAsState(
        targetValue = if (selected) AmriGo.Primary.copy(alpha = 0.15f) else Color.Transparent,
        animationSpec = tween(220),
        label = "tabBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) AmriGo.Primary.copy(alpha = 0.32f) else Color.Transparent,
        animationSpec = tween(220),
        label = "tabBorder",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) AmriGo.Primary else AmriGo.OnSurfaceVariant,
        animationSpec = tween(220),
        label = "tabContent",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.14f else 1f,
        animationSpec = spring(
            dampingRatio = 0.38f,
            stiffness = 480f,
        ),
        label = "tabIconScale",
    )
    val labelMotion = spring<Dp>(
        dampingRatio = 0.78f,
        stiffness = 520f,
    )
    val horizontalPadding by animateDpAsState(
        targetValue = if (compact) 10.dp else 12.dp,
        animationSpec = labelMotion,
        label = "tabItemHorizontalPadding",
    )
    val verticalPadding by animateDpAsState(
        targetValue = when {
            compact && selected -> 6.dp
            compact -> 8.dp
            else -> 10.dp
        },
        animationSpec = labelMotion,
        label = "tabItemVerticalPadding",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = {
                    scope.launch {
                        pulse.snapTo(0.84f)
                        pulse.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.35f,
                                stiffness = 500f,
                            ),
                        )
                    }
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = background,
            contentColor = contentColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = horizontalPadding,
                    vertical = verticalPadding,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = if (selected) null else tab.label,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            val scale = iconScale * pulse.value
                            scaleX = scale
                            scaleY = scale
                            translationY = (scale - 1f) * -4.dp.toPx()
                        },
                )
                AnimatedVisibility(
                    visible = selected,
                    enter = expandHorizontally(
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = 520f,
                        ),
                        expandFrom = Alignment.Start,
                    ) + fadeIn(animationSpec = tween(140)),
                    exit = shrinkHorizontally(
                        animationSpec = tween(170),
                        shrinkTowards = Alignment.Start,
                    ) + fadeOut(animationSpec = tween(90)),
                ) {
                    Text(
                        text = tab.label,
                        style = AmriGoType.Chip,
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}

private val BlinkTab.selectedWeight: Float
    get() = when (this) {
        BlinkTab.Home -> 1.35f
        BlinkTab.Attendance -> 1.85f
        BlinkTab.Marks -> 1.5f
        BlinkTab.Sites -> 1.5f
    }
