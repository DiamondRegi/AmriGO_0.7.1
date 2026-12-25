package dev.aums.blink.ui.sites

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import dev.aums.blink.data.sites.SiteSection
import kotlin.math.roundToInt

/** Which Sites layer a back action returns from. */
internal enum class SitesBackTarget {
    Assignment,
    FolderUp,
    Site,
}

/** Edge the predictive-back gesture entered from. */
internal enum class SitesBackEdge {
    Left,
    Right,
    None,
}

/** Destination layer that sits underneath the outgoing page and is revealed. */
internal enum class SitesBackPreview {
    CourseDetail,
    SitesList,
    Background,
}

/**
 * Pure geometry and target rules for the full-screen Sites detail back
 * transition. The predictive-back gesture follows system progress directly;
 * back-arrow taps reuse the same geometry with a short tween.
 */
internal object SitesBackMotion {
    const val EXIT_DURATION_MS = 220
    private const val MAX_SCALE_DOWN = 0.06f
    private const val MAX_TRANSLATION_FRACTION = 0.24f
    private const val MAX_SCRIM_ALPHA = 0.20f
    private const val CANCEL_DAMPING_RATIO = 0.82f
    private const val CANCEL_STIFFNESS = 520f

    fun resolveTarget(
        hasAssignment: Boolean,
        hasSite: Boolean,
        section: SiteSection,
        resourcePath: String,
    ): SitesBackTarget? = when {
        hasAssignment -> SitesBackTarget.Assignment
        !hasSite -> null
        section == SiteSection.RESOURCES && resourcePath.isNotEmpty() -> SitesBackTarget.FolderUp
        else -> SitesBackTarget.Site
    }

    fun previewFor(target: SitesBackTarget, hasSite: Boolean): SitesBackPreview = when (target) {
        SitesBackTarget.Assignment ->
            if (hasSite) SitesBackPreview.CourseDetail else SitesBackPreview.SitesList
        SitesBackTarget.Site -> SitesBackPreview.SitesList
        SitesBackTarget.FolderUp -> SitesBackPreview.Background
    }

    fun edgeSign(edge: SitesBackEdge): Float = when (edge) {
        SitesBackEdge.Right -> -1f
        SitesBackEdge.Left, SitesBackEdge.None -> 1f
    }

    /** Slight scale-down that follows the gesture progress. */
    fun scale(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return 1f - MAX_SCALE_DOWN * p
    }

    /** Page translation as a fraction of page width, following the swipe edge. */
    fun translationFraction(progress: Float, edge: SitesBackEdge): Float {
        val p = progress.coerceIn(0f, 1f)
        return MAX_TRANSLATION_FRACTION * p * edgeSign(edge)
    }

    /**
     * Gentle fade that stays mostly opaque through the drag, then clears near
     * the commit point so the destination takes over without a pop.
     */
    fun alpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return 1f - p * p * p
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
