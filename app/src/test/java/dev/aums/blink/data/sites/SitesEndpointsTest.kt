package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SitesEndpointsTest {

    @Test
    fun siteIdFromUrl_extractsSiteIdFromAssignmentDetailUrl() {
        val url = "https://aumsam.amrita.edu/portal/site/65835/tool/10e8aa7b-f483?panel=Main&sakai_action=doView_grade"
        assertEquals("65835", SitesEndpoints.siteIdFromUrl(url))
    }

    @Test
    fun siteIdFromUrl_handlesPathOnlyAndEncodedIds() {
        assertEquals("65835", SitesEndpoints.siteIdFromUrl("/portal/site/65835"))
        assertEquals("site-1", SitesEndpoints.siteIdFromUrl("https://aumsam.amrita.edu/portal/site/site-1/tool/abc"))
    }

    @Test
    fun siteIdFromUrl_rejectsUrlsWithoutSiteSegment() {
        assertNull(SitesEndpoints.siteIdFromUrl("not a url"))
        assertNull(SitesEndpoints.siteIdFromUrl("https://aumsam.amrita.edu/portal/tool/abc"))
        assertNull(SitesEndpoints.siteIdFromUrl("https://aumsam.amrita.edu/portal/site/"))
    }
}
