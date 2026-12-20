package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Test

class SiteDownloadStoreTest {

    @Test
    fun `default path saves files under AUMS and the course code`() {
        assertEquals("Download/AUMS/26AIE113/", SiteDownloadStore.mediaRelativePath("26AIE113"))
        assertEquals("26AIE113", SiteDownloadStore.courseFolder("26AIE113"))
    }

    @Test
    fun `course folders are sanitized and fall back to General`() {
        assertEquals("General", SiteDownloadStore.courseFolder(""))
        assertEquals("General", SiteDownloadStore.courseFolder("  "))
        assertEquals("General", SiteDownloadStore.courseFolder("."))
        assertEquals("26AIE_113", SiteDownloadStore.courseFolder("26AIE 113"))
    }

    @Test
    fun `file names drop paths and keep safe extensions`() {
        assertEquals("notes.pdf", SiteDownloadStore.safeFileName("../notes.pdf"))
        assertEquals("slides.pptx", SiteDownloadStore.safeFileName("slides.pptx"))
        assertEquals("file", SiteDownloadStore.safeFileName(""))
    }
}
