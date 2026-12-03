package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "world_snapshots")
data class WorldSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val worldJson: String,
    val updatedAtMillis: Long
)

@Dao
interface TownDao {
    @Query("SELECT * FROM world_snapshots WHERE id = 1")
    fun observeWorld(): Flow<WorldSnapshotEntity?>

    @Query("SELECT * FROM world_snapshots WHERE id = 1")
    suspend fun getWorldOnce(): WorldSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorld(snapshot: WorldSnapshotEntity)
}

@Database(entities = [WorldSnapshotEntity::class], version = 1, exportSchema = false)
abstract class TownDatabase : RoomDatabase() {
    abstract fun townDao(): TownDao

    companion object {
        @Volatile
        private var INSTANCE: TownDatabase? = null

        fun getInstance(context: Context): TownDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TownDatabase::class.java,
                    "modern_township.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
