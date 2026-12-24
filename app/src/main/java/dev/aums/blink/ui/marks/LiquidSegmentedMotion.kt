package dev.aums.blink.ui.marks

import kotlin.math.sqrt

internal enum class LiquidTravel { Right, Left, None }

internal data class LiquidEdgeSpring(
    val stiffness: Float,
    val dampingRatio: Float,
)

/**
 * Geometry and spring choices for the Marks/Grades liquid switcher.
 *
 * Edge positions are expressed in segment units: a selected segment at index
 * `i` spans from `i` to `i + 1`. The leading edge gets a faster, underdamped
 * spring while the trailing edge follows on a slower, nearly critically
 * damped spring. That makes the capsule stretch in the direction of travel and
 * squash vertically while preserving its area, then settle exactly on the
 * target segment. Both springs are interruptible, so rapid taps retarget from
 * the live edge position and velocity.
 */
internal object LiquidSegmentedMotion {
    const val LEADING_STIFFNESS = 520f
    const val LEADING_DAMPING = 0.72f
    const val TRAILING_STIFFNESS = 300f
    const val TRAILING_DAMPING = 0.88f
    const val HIGHLIGHT_STIFFNESS = 160f
    const val HIGHLIGHT_DAMPING = 0.90f

    /** Vertical squash remains subtle even if an edge spring is interrupted. */
    private const val MIN_VERTICAL_SCALE = 0.86f
    private const val MAX_VERTICAL_SCALE = 1.04f

    fun travel(fromIndex: Int, toIndex: Int): LiquidTravel = when {
        toIndex > fromIndex -> LiquidTravel.Right
        toIndex < fromIndex -> LiquidTravel.Left
        else -> LiquidTravel.None
    }

    /** The edge facing the direction of travel leads; the other follows. */
    fun springFor(travel: LiquidTravel, leading: Boolean): LiquidEdgeSpring = when {
        travel == LiquidTravel.None -> LiquidEdgeSpring(
            stiffness = 1_000f,
            dampingRatio = 1f,
        )

        leading -> LiquidEdgeSpring(
            stiffness = LEADING_STIFFNESS,
            dampingRatio = LEADING_DAMPING,
        )

        else -> LiquidEdgeSpring(
            stiffness = TRAILING_STIFFNESS,
            dampingRatio = TRAILING_DAMPING,
        )
    }

    fun leftTarget(segmentIndex: Int): Float = segmentIndex.toFloat()

    fun rightTarget(segmentIndex: Int): Float = segmentIndex + 1f

    fun highlightTarget(segmentIndex: Int): Float = segmentIndex + 0.5f

    fun widthInSegments(leftEdge: Float, rightEdge: Float): Float =
        (rightEdge - leftEdge).coerceAtLeast(0.5f)

    /**
     * Area-preserving squash: a capsule stretched to 1.25 segments is about
     * 10.5% shorter, and over-stretch/compression are clamped so an interrupted
     * spring can never collapse or explode the capsule.
     */
    fun verticalScale(widthInSegments: Float): Float {
        val clampedWidth = widthInSegments.coerceIn(0.9f, 1.35f)
        return (1f / sqrt(clampedWidth)).coerceIn(MIN_VERTICAL_SCALE, MAX_VERTICAL_SCALE)
    }
}
