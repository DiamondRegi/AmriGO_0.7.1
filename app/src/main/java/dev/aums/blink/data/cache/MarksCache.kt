package dev.aums.blink.data.cache

import dev.aums.blink.data.marks.MarkCell
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksComponent
import dev.aums.blink.data.marks.MarksCourse
import dev.aums.blink.data.marks.MarksReport
import dev.aums.blink.data.marks.MarksSemesterOption

data class CachedMarksReportHeader(
    val semesterId: String,
    val courseCount: Int,
    val componentCount: Int,
    val fetchedAt: Long,
)

/**
 * Maps between the marks domain models and Room tables.
 * Every query is scoped by the normalized account key so caches never mix users.
 */
class MarksCache(private val dao: MarksDao) {

    suspend fun getSemesterOptions(accountKey: String): List<MarksSemesterOption> =
        dao.getSemesterOptions(accountKey).map { entity ->
            MarksSemesterOption(id = entity.semesterId, label = entity.label)
        }

    suspend fun replaceSemesterOptions(
        accountKey: String,
        options: List<MarksSemesterOption>,
    ) {
        dao.replaceSemesterOptions(
            accountKey = accountKey,
            options = options.mapIndexed { index, option ->
                CachedMarksSemesterOptionEntity(
                    accountKey = accountKey,
                    semesterId = option.id,
                    label = option.label,
                    orderIndex = index,
                )
            },
        )
    }

    suspend fun getReport(accountKey: String, semesterId: String): MarksReport? {
        val header = dao.getReport(accountKey, semesterId) ?: return null
        val courses = dao.getCourses(accountKey, semesterId).map { entity ->
            MarksCourse(code = entity.code)
        }
        val valuesByCell = dao.getValues(accountKey, semesterId).associateBy { entity ->
            entity.componentPosition to entity.coursePosition
        }
        val components = dao.getComponents(accountKey, semesterId).map { entity ->
            MarksComponent(
                examName = entity.examName,
                academicPeriod = entity.academicPeriod,
                examType = entity.examType,
                cells = courses.indices.map { courseIndex ->
                    val value = valuesByCell[entity.position to courseIndex]
                    if (value == null) {
                        MarkCell(display = "", value = null, status = MarkCellStatus.EMPTY)
                    } else {
                        MarkCell(
                            display = value.display,
                            value = value.numericValue,
                            status = runCatching { MarkCellStatus.valueOf(value.status) }
                                .getOrDefault(MarkCellStatus.OTHER),
                        )
                    }
                },
            )
        }
        return MarksReport(
            semesterId = header.semesterId,
            semesterLabel = header.semesterLabel,
            courses = courses,
            components = components,
            fetchedAt = header.fetchedAt,
        )
    }

    suspend fun saveReport(accountKey: String, report: MarksReport) {
        val values = mutableListOf<CachedMarksValueEntity>()
        report.components.forEachIndexed { componentIndex, component ->
            report.courses.indices.forEach { courseIndex ->
                val cell = component.cells.getOrNull(courseIndex)
                    ?: MarkCell(display = "", value = null, status = MarkCellStatus.EMPTY)
                values += CachedMarksValueEntity(
                    accountKey = accountKey,
                    semesterId = report.semesterId,
                    componentPosition = componentIndex,
                    coursePosition = courseIndex,
                    display = cell.display,
                    numericValue = cell.value,
                    status = cell.status.name,
                )
            }
        }

        dao.saveReport(
            report = CachedMarksReportEntity(
                accountKey = accountKey,
                semesterId = report.semesterId,
                semesterLabel = report.semesterLabel,
                courseCount = report.courses.size,
                componentCount = report.components.size,
                fetchedAt = report.fetchedAt,
            ),
            courses = report.courses.mapIndexed { index, course ->
                CachedMarksCourseEntity(
                    accountKey = accountKey,
                    semesterId = report.semesterId,
                    position = index,
                    code = course.code,
                )
            },
            components = report.components.mapIndexed { index, component ->
                CachedMarksComponentEntity(
                    accountKey = accountKey,
                    semesterId = report.semesterId,
                    position = index,
                    examName = component.examName,
                    academicPeriod = component.academicPeriod,
                    examType = component.examType,
                )
            },
            values = values,
        )
    }

    suspend fun getReportHeaders(accountKey: String): List<CachedMarksReportHeader> =
        dao.getReportHeaders(accountKey).map { entity ->
            CachedMarksReportHeader(
                semesterId = entity.semesterId,
                courseCount = entity.courseCount,
                componentCount = entity.componentCount,
                fetchedAt = entity.fetchedAt,
            )
        }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
