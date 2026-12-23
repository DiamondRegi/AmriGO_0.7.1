package dev.aums.blink.data.cache

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Stable keys of Home feed items the student has already seen, per account.
 * Used to mark genuinely new assignments, grades, and marks with the NEW dot.
 */
@Entity(
    tableName = "home_feed_seen",
    primaryKeys = ["account_key", "item_key"],
)
data class CachedFeedSeenEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "item_key") val itemKey: String,
    @ColumnInfo(name = "seen_at") val seenAt: Long,
)

@Dao
interface HomeSeenDao {

    @Query("SELECT item_key FROM home_feed_seen WHERE account_key = :accountKey")
    suspend fun getSeenKeys(accountKey: String): List<String>

    @Query("SELECT * FROM home_feed_seen WHERE account_key = :accountKey")
    suspend fun getSeenEntries(accountKey: String): List<CachedFeedSeenEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeen(entries: List<CachedFeedSeenEntity>)

    @Query("DELETE FROM home_feed_seen")
    suspend fun clearAll()
}
