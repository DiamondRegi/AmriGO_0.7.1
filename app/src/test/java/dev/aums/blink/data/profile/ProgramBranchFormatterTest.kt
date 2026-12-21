package dev.aums.blink.data.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgramBranchFormatterTest {

    @Test
    fun formatsCompactPortalValueWithYear() {
        assertEquals("B.Tech · AIE", ProgramBranchFormatter.format("B-Tech2026 AIE"))
        assertEquals("B.Tech · AIE", ProgramBranchFormatter.format("B.Tech 2026 AIE"))
        assertEquals("B.Tech · CSE", ProgramBranchFormatter.format("B-Tech2026 CSE"))
    }

    @Test
    fun normalisesProgrammeNames() {
        assertEquals("M.Tech · CSE", ProgramBranchFormatter.format("M-Tech2026 CSE"))
        assertEquals("B.Sc · Physics", ProgramBranchFormatter.format("BSc 2026 Physics"))
        assertEquals("B.Com · Finance", ProgramBranchFormatter.format("B-Com2026 Finance"))
    }

    @Test
    fun keepsAlreadyFormattedValueAndDropsDuplicateSeparators() {
        assertEquals("B.Tech · AIE", ProgramBranchFormatter.format("B.Tech · AIE"))
        assertEquals("B.Tech · CSE · AIE", ProgramBranchFormatter.format("B.Tech  CSE   AIE"))
    }

    @Test
    fun handlesBlankAndProgrammeOnlyValues() {
        assertEquals("", ProgramBranchFormatter.format(""))
        assertEquals("", ProgramBranchFormatter.format("   "))
        assertEquals("B.Tech", ProgramBranchFormatter.format("B-Tech2026"))
    }
}
