package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteFileStoreTest {

    @Test
    fun `sanitize removes directories and unsafe filename characters`() {
        assertEquals("evil.txt", SiteFileStore.sanitize("../evil.txt"))
        assertEquals("evil.txt", SiteFileStore.sanitize("..\\..\\evil.txt"))
        assertEquals("my_file.pdf", SiteFileStore.sanitize("my file.pdf"))
        assertEquals("", SiteFileStore.sanitize("../../"))
        assertEquals("report_2026.pdf", SiteFileStore.sanitize("report 2026.pdf"))
    }

    @Test
    fun `sanitize caps very long names`() {
        val name = SiteFileStore.sanitize("a".repeat(200) + ".pdf")
        assertEquals(96, name.length)
        assertTrue(name.all { character -> character == 'a' })
    }
}
