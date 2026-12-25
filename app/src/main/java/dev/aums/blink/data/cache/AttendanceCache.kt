package dev.aums.blink.data.cache

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.attendance.AttendanceSemesterOption
import dev.aums.blink.data.profile.StudentProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class CachedReportHeader(
    val semesterId: String,
    val courseCount: Int,
    val fetchedAt: Long,
)

/**
 * Maps between the attendance domain models and Room tables.
 * Every query is scoped by the normalized account key so caches never mix users.
 */
class AttendanceCache(private val dao: AttendanceDao) {

    suspend fun getSemesterOptions(accountKey: String): List<AttendanceSemesterOption> =
        dao.getSemesterOptions(accountKey).map { entity ->
            AttendanceSemesterOption(id = entity.semesterId, label = entity.label)
        }

    suspend fun replaceSemesterOptions(
        accountKey: String,
        options: List<AttendanceSemesterOption>,
    ) {
        dao.replaceSemesterOptions(
            accountKey = accountKey,
            options = options.mapIndexed { index, option ->
                CachedSemesterOptionEntity(
                    accountKey = accountKey,
                    semesterId = option.id,
                    label = option.label,
                    orderIndex = index,
                )
            },
        )
    }

    suspend fun getReport(accountKey: String, semesterId: String): AttendanceReport? {
        val header = dao.getReport(accountKey, semesterId) ?: return null
        val courses = dao.getCourses(accountKey, semesterId).map { entity ->
            AttendanceCourse(
                code = entity.code,
                name = entity.name,
                type = entity.type,
                academicPeriod = entity.academicPeriod,
                examType = entity.examType,
                classesHeld = entity.classesHeld,
                classesAttended = entity.classesAttended,
                percentage = entity.percentage,
            )
        }
        return AttendanceReport(
            semesterId = header.semesterId,
            semesterLabel = header.semesterLabel,
            courses = courses,
            overallPercentage = header.overallPercentage,
            fetchedAt = header.fetchedAt,
            studentProfile = dao.getStudentProfile(accountKey)?.toModel(),
        )
    }

    suspend fun getStudentProfile(accountKey: String): StudentProfile? =
        dao.getStudentProfile(accountKey)?.toModel()

    fun observeStudentProfile(accountKey: String): Flow<StudentProfile?> =
        dao.observeStudentProfile(accountKey).map { entity -> entity?.toModel() }

    suspend fun getStudentPhoto(accountKey: String): ByteArray? =
        dao.getStudentPhoto(accountKey)

    suspend fun getStudentPhotoPersonId(accountKey: String): String? =
        dao.getStudentPhotoPersonId(accountKey)

    fun observeStudentPhoto(accountKey: String): Flow<ByteArray?> =
        dao.observeStudentPhoto(accountKey)

    suspend fun saveStudentPhoto(
        accountKey: String,
        bytes: ByteArray,
        personId: String? = null,
    ) {
        dao.insertStudentPhoto(
            CachedStudentPhotoEntity(
                accountKey = accountKey,
                photo = bytes,
                fetchedAt = System.currentTimeMillis(),
                personId = personId,
            ),
        )
    }

    suspend fun deleteStudentPhoto(accountKey: String) {
        dao.deleteStudentPhoto(accountKey)
    }

    suspend fun saveReport(accountKey: String, report: AttendanceReport) {
        report.studentProfile?.let { profile ->
            dao.insertStudentProfile(
                CachedStudentProfileEntity(
                    accountKey = accountKey,
                    name = profile.name,
                    rollNumber = profile.rollNumber,
                    programBranch = profile.programBranch,
                    fetchedAt = report.fetchedAt,
                ),
            )
        }
        dao.saveReport(
            report = CachedAttendanceReportEntity(
                accountKey = accountKey,
                semesterId = report.semesterId,
                semesterLabel = report.semesterLabel,
                overallPercentage = report.overallPercentage,
                courseCount = report.courses.size,
                fetchedAt = report.fetchedAt,
            ),
            courses = report.courses.mapIndexed { index, course ->
                CachedAttendanceCourseEntity(
                    accountKey = accountKey,
                    semesterId = report.semesterId,
                    position = index,
                    code = course.code,
                    name = course.name,
                    type = course.type,
                    academicPeriod = course.academicPeriod,
                    examType = course.examType,
                    classesHeld = course.classesHeld,
                    classesAttended = course.classesAttended,
                    percentage = course.percentage,
                )
            },
        )
    }

    suspend fun getReportHeaders(accountKey: String): List<CachedReportHeader> =
        dao.getReportHeaders(accountKey).map { entity ->
            CachedReportHeader(
                semesterId = entity.semesterId,
                courseCount = entity.courseCount,
                fetchedAt = entity.fetchedAt,
            )
        }

    suspend fun clearAll() {
        dao.clearAll()
    }
}

private fun CachedStudentProfileEntity.toModel(): StudentProfile =
    StudentProfile(
        name = name,
        rollNumber = rollNumber,
        programBranch = programBranch,
    )
