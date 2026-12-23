package dev.aums.blink.data.sites

/**
 * Resolves which site term (semester) is shown in the Sites list. Keeps the
 * student's selection while it still exists in the loaded terms and falls
 * back to the newest term (terms are ordered newest-first by [SiteTermOrder]).
 */
object SiteTermSelection {

    fun resolve(terms: List<SiteTerm>, selectedTitle: String?): String? =
        selectedTitle?.takeIf { title -> terms.any { it.title == title } }
            ?: terms.firstOrNull()?.title

    fun termContaining(terms: List<SiteTerm>, siteId: String): SiteTerm? =
        terms.firstOrNull { term -> term.sites.any { site -> site.id == siteId } }
}
