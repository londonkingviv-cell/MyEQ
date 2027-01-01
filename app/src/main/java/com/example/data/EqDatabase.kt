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

@Entity(tableName = "custom_presets")
data class PresetEntity(
  @PrimaryKey val id: String,
  val name: String,
  val description: String,
  val jsonPayload: String,
  val createdAtMs: Long
)

@Entity(tableName = "output_assignments")
data class OutputAssignmentEntity(
  @PrimaryKey val outputTypeId: String,
  val presetId: String
)

@Dao
interface PresetDao {
  @Query("SELECT * FROM custom_presets ORDER BY createdAtMs DESC")
  fun observeCustomPresets(): Flow<List<PresetEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPreset(entity: PresetEntity)

  @Query("DELETE FROM custom_presets WHERE id = :id")
  suspend fun deletePresetById(id: String)

  @Query("SELECT * FROM output_assignments")
  fun observeOutputAssignments(): Flow<List<OutputAssignmentEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertOutputAssignment(entity: OutputAssignmentEntity)
}

@Database(
  entities = [PresetEntity::class, OutputAssignmentEntity::class],
  version = 1,
  exportSchema = false
)
abstract class EqDatabase : RoomDatabase() {
  abstract fun presetDao(): PresetDao

  companion object {
    @Volatile
    private var instance: EqDatabase? = null

    fun get(context: Context): EqDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          EqDatabase::class.java,
          "myeq_studio.db"
        ).build().also { instance = it }
      }
    }
  }
}
