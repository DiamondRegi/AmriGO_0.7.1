package dev.aums.blink.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindsTest {

    @Test
    fun imageAndDocumentExtensionsMapToFormats() {
        assertEquals(FileKind.IMAGE, FileKinds.from("photo.JPG"))
        assertEquals(FileKind.IMAGE, FileKinds.from("diagram.png"))
        assertEquals(FileKind.PDF, FileKinds.from("report.pdf"))
        assertEquals(FileKind.WORD, FileKinds.from("notes.DOCX"))
        assertEquals(FileKind.WORD, FileKinds.from("letter.doc"))
        assertEquals(FileKind.SLIDES, FileKinds.from("deck.pptx"))
        assertEquals(FileKind.SLIDES, FileKinds.from("talk.ppt"))
        assertEquals(FileKind.SHEET, FileKinds.from("marks.xlsx"))
        assertEquals(FileKind.SHEET, FileKinds.from("sheet.csv"))
        assertEquals(FileKind.ARCHIVE, FileKinds.from("bundle.zip"))
        assertEquals(FileKind.TEXT, FileKinds.from("readme.md"))
        assertEquals(FileKind.TEXT, FileKinds.from("Main.kt"))
    }

    @Test
    fun mimeTypeFallbackIsUsedWhenExtensionIsMissing() {
        assertEquals(FileKind.IMAGE, FileKinds.from("scan", "image/png"))
        assertEquals(FileKind.PDF, FileKinds.from("scan", "application/pdf"))
        assertEquals(FileKind.WORD, FileKinds.from("scan", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertEquals(FileKind.SLIDES, FileKinds.from("scan", "application/vnd.ms-powerpoint"))
        assertEquals(FileKind.SHEET, FileKinds.from("scan", "application/vnd.ms-excel"))
        assertEquals(FileKind.ARCHIVE, FileKinds.from("scan", "application/zip"))
    }

    @Test
    fun unknownOrMissingTypeIsGeneric() {
        assertEquals(FileKind.GENERIC, FileKinds.from("mystery"))
        assertEquals(FileKind.GENERIC, FileKinds.from("mystery.bin"))
        assertEquals(FileKind.GENERIC, FileKinds.from("mystery", "application/octet-stream"))
        assertEquals(FileKind.GENERIC, FileKinds.from(""))
    }
}
