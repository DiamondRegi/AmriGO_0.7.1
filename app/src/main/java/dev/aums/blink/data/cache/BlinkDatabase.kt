package dev.aums.blink.data.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CachedSemesterOptionEntity::class,
        CachedAttendanceReportEntity::class,
        CachedAttendanceCourseEntity::class,
        CachedMarksSemesterOptionEntity::class,
        CachedMarksReportEntity::class,
        CachedMarksCourseEntity::class,
        CachedMarksComponentEntity::class,
        CachedMarksValueEntity::class,
        CachedStudentProfileEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class BlinkDatabase : RoomDatabase() {

    abstract fun attendanceDao(): AttendanceDao

    abstract fun marksDao(): MarksDao

    companion object {
        private const val NAME = "aums_blink.db"

        /**
         * Adds the Phase 4 marks cache tables. Attendance tables are untouched,
         * so upgrading students keep their cached attendance.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_semester_options` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`label` TEXT NOT NULL, " +
                        "`order_index` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_reports` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`semester_label` TEXT NOT NULL, " +
                        "`course_count` INTEGER NOT NULL, " +
                        "`component_count` INTEGER NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_courses` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`code` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`, `position`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_components` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`exam_name` TEXT NOT NULL, " +
                        "`academic_period` TEXT NOT NULL, " +
                        "`exam_type` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`, `position`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `marks_values` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`semester_id` TEXT NOT NULL, " +
                        "`component_position` INTEGER NOT NULL, " +
                        "`course_position` INTEGER NOT NULL, " +
                        "`display` TEXT NOT NULL, " +
                        "`numeric_value` REAL, " +
                        "`status` TEXT NOT NULL, " +
                        "PRIMARY KEY(`account_key`, `semester_id`, " +
                        "`component_position`, `course_position`))",
                )
            }
        }

        /**
         * Adds the Phase 5 student profile cache table (name, roll number,
         * branch) parsed from the attendance page for Settings.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `student_profiles` (" +
                        "`account_key` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`roll_number` TEXT NOT NULL, " +
                        "`program_branch` TEXT NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`account_key`))",
                )
            }
        }

        fun create(context: Context): BlinkDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BlinkDatabase::class.java,
                NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
