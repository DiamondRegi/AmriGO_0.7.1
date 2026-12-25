package dev.aums.blink.data.cache

import dev.aums.blink.data.grades.GradeEntry
import dev.aums.blink.data.grades.GradesReport

/**
 * Maps between the grades domain models and Room tables. Every query is scoped
 * by the normalized account key so caches never mix users.
 */
class GradesCache(private val dao: GradesDao) {

    suspend fun getReport(accountKey: String, semesterId: String): GradesReport? {
        val header = dao.getReport(accountKey, semesterId) ?: return null
        val entries = dao.getEntries(accountKey, semesterId).map { entity ->
            GradeEntry(
                semester = entity.rowSemester,
                courseCode = entity.courseCode,
                courseName = entity.courseName,
                academicTermPeriod = entity.academicTermPeriod,
                type = entity.courseType,
                grade = entity.grade,
            )
        }
        return GradesReport(
            semesterId = header.semesterId,
            semesterLabel = header.semesterLabel,
            status = header.status,
            entries = entries,
            fetchedAt = header.fetchedAt,
            officialCgpa = header.officialCgpa,
            officialSgpa = header.officialSgpa,
        )
    }

    suspend fun saveReport(accountKey: String, report: GradesReport) {
        dao.saveReport(
            report = CachedGradesReportEntity(
                accountKey = accountKey,
                semesterId = report.semesterId,
                semesterLabel = report.semesterLabel,
                status = report.status,
                entryCount = report.entries.size,
                fetchedAt = report.fetchedAt,
                officialCgpa = report.officialCgpa,
                officialSgpa = report.officialSgpa,
            ),
            entries = report.entries.mapIndexed { index, entry ->
                CachedGradeEntryEntity(
                    accountKey = accountKey,
                    semesterId = report.semesterId,
                    position = index,
                    rowSemester = entry.semester,
                    courseCode = entry.courseCode,
                    courseName = entry.courseName,
                    academicTermPeriod = entry.academicTermPeriod,
                    courseType = entry.type,
                    grade = entry.grade,
                )
            },
        )
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
