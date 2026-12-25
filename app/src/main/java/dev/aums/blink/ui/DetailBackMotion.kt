package dev.aums.blink.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.roundToInt

/** Edge a full-screen detail page's predictive-back gesture entered from. */
internal enum class DetailBackEdge {
    Left,
    Right,
    None,
}

/**
 * Pure geometry and motion math shared by full-screen detail back transitions
 * (Sites detail and the Marks course-credits page). A predictive-back gesture
 * follows system progress directly; back-arrow taps reuse the same geometry
 * with a short exit tween.
 */
internal object DetailBackMotion {
    const val EXIT_DURATION_MS = 220
    const val OPEN_DURATION_MS = 240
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

    /**
     * Content fade during the enter slide. Starts partly visible so the first
     * frame over the opaque ground never reads as a blank flash, then eases to
     * full opacity as the slide settles.
     */
    fun openAlpha(open: Float): Float {
        val o = open.coerceIn(0f, 1f)
        return 0.35f + 0.65f * o
    }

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
