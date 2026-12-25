package dev.aums.blink.ui.settings

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.aums.blink.ui.DetailBackEdge
import dev.aums.blink.ui.DetailBackMotion
import dev.aums.blink.ui.DetailForwardMotion
import dev.aums.blink.ui.theme.AmriGo
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Full-screen Settings layer over the retained app shell. It opens with the
 * same Material 3 shared-axis X forward transition as the course-credits page
 * and the Sites detail stack, and closes with the same predictive-back motion:
 * a system back gesture follows the drag directly, while the in-page back
 * arrow reuses that geometry with a short exit tween. The shell hides its top
 * bar and floating tab pill while this layer is open.
 */
@Composable
internal fun SettingsLayer(
    forwardMotion: DetailForwardMotion? = null,
    onOpenFinished: () -> Unit = {},
    onExitStarted: () -> Unit = {},
    onClose: () -> Unit,
    onOpenProfile: () -> Unit = {},
    content: @Composable (
        onBack: () -> Unit,
        onOpenProfile: () -> Unit,
    ) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var openProgress by remember { mutableFloatStateOf(0f) }
    val backProgress = remember { Animatable(0f) }
    var backEdge by remember { mutableStateOf(DetailBackEdge.None) }
    var closing by remember { mutableStateOf(false) }
    var cancelJob by remember { mutableStateOf<Job?>(null) }
    var exitJob by remember { mutableStateOf<Job?>(null) }
    val backGeneration = remember { intArrayOf(0) }

    LaunchedEffect(Unit) {
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) {
            openProgress = 1f
        } else {
            forwardMotion?.start()
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = DetailBackMotion.OPEN_DURATION_MS,
                    easing = FastOutSlowInEasing,
                ),
            ) { value, _ ->
                openProgress = value
                forwardMotion?.update(value)
            }
            openProgress = 1f
            forwardMotion?.update(1f)
        }
        if (!closing) onOpenFinished()
    }

    val startBackExit: () -> Unit = {
        if (!closing) {
            closing = true
            ++backGeneration[0]
            cancelJob?.cancel()
            exitJob?.cancel()
            backEdge = DetailBackEdge.None
            onExitStarted()
            exitJob = scope.launch {
                val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                backProgress.snapTo(0f)
                if (scale == 0f) {
                    backProgress.snapTo(1f)
                } else {
                    backProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = DetailBackMotion.EXIT_DURATION_MS,
                            easing = FastOutSlowInEasing,
                        ),
                    )
                }
                backEdge = DetailBackEdge.None
                backProgress.snapTo(0f)
                onClose()
            }
        }
    }

    PredictiveBackHandler(enabled = !closing) { progressFlow ->
        val generation = ++backGeneration[0]
        cancelJob?.cancel()
        exitJob?.cancel()
        backEdge = DetailBackEdge.None
        backProgress.snapTo(0f)
        try {
            progressFlow.collect { event ->
                val edge = when (event.swipeEdge) {
                    BackEventCompat.EDGE_LEFT -> DetailBackEdge.Left
                    BackEventCompat.EDGE_RIGHT -> DetailBackEdge.Right
                    else -> DetailBackEdge.None
                }
                if (edge != DetailBackEdge.None) backEdge = edge
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            closing = true
            onExitStarted()
            val current = backProgress.value
            val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            if (current < 0.999f) {
                if (scale == 0f) {
                    backProgress.snapTo(1f)
                } else {
                    backProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = DetailBackMotion.commitDurationMs(current),
                            easing = FastOutSlowInEasing,
                        ),
                    )
                }
            }
            backEdge = DetailBackEdge.None
            backProgress.snapTo(0f)
            onClose()
        } catch (e: CancellationException) {
            if (generation == backGeneration[0]) {
                cancelJob = scope.launch {
                    if (generation != backGeneration[0]) return@launch
                    val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                    if (scale == 0f) {
                        backProgress.snapTo(0f)
                    } else {
                        backProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = DetailBackMotion.cancelSpring(),
                        )
                    }
                    if (generation == backGeneration[0] && backProgress.value <= 0.001f) {
                        backEdge = DetailBackEdge.None
                    }
                }
            }
            throw e
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Scrim darkens the retained shell underneath while Settings is being
        // swiped away.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (closing) 0f else DetailBackMotion.scrimAlpha(backProgress.value)
                }
                .background(Color.Black),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = backProgress.value
                    val open = openProgress
                    val scale = DetailBackMotion.scale(progress)
                    val slideSign = DetailBackMotion.forwardSlideSign(isRtl)
                    val openOffset =
                        DetailBackMotion.incomingSlideFraction(open) *
                            DetailBackMotion.FORWARD_SLIDE_DISTANCE_DP.dp.toPx() *
                            -slideSign
                    scaleX = scale
                    scaleY = scale
                    translationX =
                        DetailBackMotion.translationFraction(progress, backEdge) * size.width +
                            openOffset
                    alpha = DetailBackMotion.alpha(progress) *
                        DetailBackMotion.incomingAlpha(open)
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AmriGo.Surface),
            ) {
                content(startBackExit, onOpenProfile)
            }
        }
    }
}
