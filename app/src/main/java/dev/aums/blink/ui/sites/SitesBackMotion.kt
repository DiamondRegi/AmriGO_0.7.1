package dev.aums.blink.ui.sites

import androidx.compose.animation.core.SpringSpec
import dev.aums.blink.data.sites.SiteSection
import dev.aums.blink.ui.DetailBackMotion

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
 * transition. Motion math is shared with other detail pages through
 * [DetailBackMotion]; Sites-specific target/preview resolution stays here.
 */
internal object SitesBackMotion {
    const val EXIT_DURATION_MS = DetailBackMotion.EXIT_DURATION_MS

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
    fun scale(progress: Float): Float = DetailBackMotion.scale(progress)

    /** Page translation as a fraction of page width, following the swipe edge. */
    fun translationFraction(progress: Float, edge: SitesBackEdge): Float =
        DetailBackMotion.translationFraction(progress, edgeSign(edge))

    /**
     * Gentle fade that stays mostly opaque through the drag, then clears near
     * the commit point so the destination takes over without a pop.
     */
    fun alpha(progress: Float): Float = DetailBackMotion.alpha(progress)

    /** Subtle scrim over the destination beneath the outgoing page. */
    fun scrimAlpha(progress: Float): Float = DetailBackMotion.scrimAlpha(progress)

    /** Short exit tween used for committed gestures and back-arrow taps. */
    fun commitDurationMs(progress: Float): Int = DetailBackMotion.commitDurationMs(progress)

    /** Spring used when a predictive-back gesture is cancelled. */
    fun cancelSpring(): SpringSpec<Float> = DetailBackMotion.cancelSpring()
}
