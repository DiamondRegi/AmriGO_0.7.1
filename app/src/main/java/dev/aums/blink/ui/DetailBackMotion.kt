package dev.aums.blink.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/** Edge a full-screen detail page's predictive-back gesture entered from. */
internal enum class DetailBackEdge {
    Left,
    Right,
    None,
}

/**
 * Shell-wide forward transition state for Material's Android "forward and
 * backward" pattern (Shared axis X): the outgoing shell fades and slides out
 * first, then the incoming full-screen detail fades and slides in. Only active
 * while a detail page opens from the shell, so the rest of the shell stays
 * untouched at rest and on exit.
 */
@Stable
class DetailForwardMotion {
    var isDriving by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(1f)
        private set

    fun start() {
        isDriving = true
        progress = 0f
    }

    fun update(value: Float) {
        if (isDriving) progress = value.coerceIn(0f, 1f)
    }

    fun reset() {
        isDriving = false
        progress = 1f
    }
}

/**
 * Pure geometry and motion math shared by full-screen detail transitions
 * (Sites detail and the Marks course-credits page). A predictive-back gesture
 * follows system progress directly; back-arrow taps reuse the same geometry
 * with a short exit tween. Forward opens follow Android's default forward and
 * backward pattern: a 30dp shared-axis X slide paired with a fade-through
 * whose outgoing alpha clears by 35% before the incoming page appears.
 */
internal object DetailBackMotion {
    const val EXIT_DURATION_MS = 220
    const val OPEN_DURATION_MS = 300
    const val FORWARD_SLIDE_DISTANCE_DP = 30f
    const val FADE_THROUGH_THRESHOLD = 0.35f
    private const val MAX_SCALE_DOWN = 0.06f
    private const val MAX_TRANSLATION_FRACTION = 0.24f
    private const val MAX_SCRIM_ALPHA = 0.20f
    private const val CANCEL_DAMPING_RATIO = 0.82f
    private const val CANCEL_STIFFNESS = 520f

    fun edgeSign(edge: DetailBackEdge): Float = when (edge) {
        DetailBackEdge.Right -> -1f
        DetailBackEdge.Left, DetailBackEdge.None -> 1f
    }

    /** Slight scale-down that follows the gesture progress. */
    fun scale(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return 1f - MAX_SCALE_DOWN * p
    }

    /** Page translation as a fraction of page width, following the swipe edge. */
    fun translationFraction(progress: Float, edge: DetailBackEdge): Float =
        translationFraction(progress, edgeSign(edge))

    /** Page translation as a fraction of page width for a pre-resolved edge sign. */
    fun translationFraction(progress: Float, edgeSign: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return MAX_TRANSLATION_FRACTION * p * edgeSign
    }

    /**
     * Gentle fade that stays mostly opaque through the drag, then clears near
     * the commit point so the destination takes over without a pop.
     */
    fun alpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return 1f - p * p * p
    }

    /** Outgoing shell/detail opacity during the first 35% of a forward open. */
    fun outgoingAlpha(open: Float): Float {
        val o = open.coerceIn(0f, 1f)
        return (1f - o / FADE_THROUGH_THRESHOLD).coerceIn(0f, 1f)
    }

    /** Incoming detail opacity during the final 65% of a forward open. */
    fun incomingAlpha(open: Float): Float {
        val o = open.coerceIn(0f, 1f)
        val start = FADE_THROUGH_THRESHOLD
        return ((o - start) / (1f - start)).coerceIn(0f, 1f)
    }

    /** Outgoing slide distance fraction (0→1 across the whole forward open). */
    fun outgoingSlideFraction(open: Float): Float = open.coerceIn(0f, 1f)

    /** Incoming slide fraction remaining from its off-rest position (1→0). */
    fun incomingSlideFraction(open: Float): Float = 1f - open.coerceIn(0f, 1f)

    /**
     * Horizontal travel direction for a forward open. In LTR the incoming
     * screen enters from the right and the outgoing screen exits left; RTL
     * mirrors the motion.
     */
    fun forwardSlideSign(isRtl: Boolean): Float = if (isRtl) 1f else -1f

    /** Subtle scrim over the destination beneath the outgoing page. */
    fun scrimAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return MAX_SCRIM_ALPHA * 4f * p * (1f - p)
    }

    /** Short exit tween used for committed gestures and back-arrow taps. */
    fun commitDurationMs(progress: Float): Int {
        val remaining = 1f - progress.coerceIn(0f, 1f)
        return maxOf(60, (EXIT_DURATION_MS * remaining).roundToInt())
    }

    /** Spring used when a predictive-back gesture is cancelled. */
    fun cancelSpring(): SpringSpec<Float> = spring(
        dampingRatio = CANCEL_DAMPING_RATIO,
        stiffness = CANCEL_STIFFNESS,
    )
}
