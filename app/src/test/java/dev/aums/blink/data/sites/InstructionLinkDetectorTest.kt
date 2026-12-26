package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstructionLinkDetectorTest {

    @Test
    fun `plain instructions without links stay a single text segment`() {
        val text = "Read chapters 1-3 and submit the PDF."
        assertEquals(
            listOf(InstructionSegment.PlainText(text)),
            InstructionLinkDetector.split(text),
        )
    }

    @Test
    fun `empty instructions produce no segments`() {
        assertEquals(emptyList<InstructionSegment>(), InstructionLinkDetector.split(""))
    }

    @Test
    fun `detects an https link in a sentence and leaves trailing punctuation as text`() {
        val text = "Submit your form at https://forms.gle/AbC123, and upload the PDF."
        assertEquals(
            listOf(
                InstructionSegment.PlainText("Submit your form at "),
                InstructionSegment.WebLink(
                    text = "https://forms.gle/AbC123",
                    url = "https://forms.gle/AbC123",
                ),
                InstructionSegment.PlainText(", and upload the PDF."),
            ),
            InstructionLinkDetector.split(text),
        )
    }

    @Test
    fun `detects http and www links and normalises www to https`() {
        val text = "Old: http://example.com/a?b=1&c=2 and www.example.org/help."
        assertEquals(
            listOf(
                InstructionSegment.PlainText("Old: "),
                InstructionSegment.WebLink(
                    text = "http://example.com/a?b=1&c=2",
                    url = "http://example.com/a?b=1&c=2",
                ),
                InstructionSegment.PlainText(" and "),
                InstructionSegment.WebLink(
                    text = "www.example.org/help",
                    url = "https://www.example.org/help",
                ),
                InstructionSegment.PlainText("."),
            ),
            InstructionLinkDetector.split(text),
        )
    }

    @Test
    fun `keeps balanced parentheses in the link and drops unmatched closing brackets`() {
        val text = "(see https://en.wikipedia.org/wiki/Python_(programming_language)) " +
            "and [https://example.com/docs]"
        assertEquals(
            listOf(
                InstructionSegment.PlainText("(see "),
                InstructionSegment.WebLink(
                    text = "https://en.wikipedia.org/wiki/Python_(programming_language)",
                    url = "https://en.wikipedia.org/wiki/Python_(programming_language)",
                ),
                InstructionSegment.PlainText(") and ["),
                InstructionSegment.WebLink(
                    text = "https://example.com/docs",
                    url = "https://example.com/docs",
                ),
                InstructionSegment.PlainText("]"),
            ),
            InstructionLinkDetector.split(text),
        )
    }

    @Test
    fun `detects multiple links without losing any original characters`() {
        val text = "A https://one.example.com/x, B www.two.example.com/y?z=1. " +
            "C https://three.example.com"
        val segments = InstructionLinkDetector.split(text)
        val rebuilt = segments.joinToString(separator = "") { segment ->
            when (segment) {
                is InstructionSegment.PlainText -> segment.text
                is InstructionSegment.WebLink -> segment.text
            }
        }
        assertEquals(text, rebuilt)
        assertEquals(
            listOf(
                "https://one.example.com/x",
                "https://www.two.example.com/y?z=1",
                "https://three.example.com",
            ),
            segments.filterIsInstance<InstructionSegment.WebLink>().map { it.url },
        )
    }

    @Test
    fun `unsafe or unsupported schemes stay plain text`() {
        val text = "javascript:alert(1) mailto:student@example.com ftp://files.example.com/data"
        assertEquals(
            listOf(InstructionSegment.PlainText(text)),
            InstructionLinkDetector.split(text),
        )
    }

    @Test
    fun `malformed or hostless urls stay plain text`() {
        val text = "Not a link: https:// or https://localhost/path or www."
        assertEquals(
            listOf(InstructionSegment.PlainText(text)),
            InstructionLinkDetector.split(text),
        )
    }

    @Test
    fun `does not linkify a url glued to a preceding word or an email`() {
        val text = "abchttps://example.com and user@www.example.com"
        val segments = InstructionLinkDetector.split(text)
        assertTrue(segments.none { it is InstructionSegment.WebLink })
        assertEquals(listOf(InstructionSegment.PlainText(text)), segments)
    }
}
