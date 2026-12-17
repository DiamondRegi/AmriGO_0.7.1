package dev.aums.blink.data.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedSemesterOptionEntity::class,
        CachedAttendanceReportEntity::class,
        CachedAttendanceCourseEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class BlinkDatabase : RoomDatabase() {

    abstract fun attendanceDao(): AttendanceDao

    companion object {
        private const val NAME = "aums_blink.db"

        fun create(context: Context): BlinkDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                BlinkDatabase::class.java,
                NAME,
            ).build()
    }
}
