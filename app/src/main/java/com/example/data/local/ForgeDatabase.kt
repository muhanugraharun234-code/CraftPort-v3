package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface PortedModDao {
    @Query("SELECT * FROM ported_mods ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PortedModEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PortedModEntity): Long

    @Query("DELETE FROM ported_mods WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM ported_mods")
    suspend fun clearAll()
}

@Dao
interface CustomSkinDao {
    @Query("SELECT * FROM custom_skins ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomSkinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CustomSkinEntity): Long

    @Query("DELETE FROM custom_skins WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM custom_skins")
    suspend fun clearAll()
}

@Database(
    entities = [PortedModEntity::class, CustomSkinEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BedrockForgeDatabase : RoomDatabase() {
    abstract fun portedModDao(): PortedModDao
    abstract fun customSkinDao(): CustomSkinDao

    companion object {
        @Volatile
        private var INSTANCE: BedrockForgeDatabase? = null

        fun getInstance(context: Context): BedrockForgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BedrockForgeDatabase::class.java,
                    "bedrock_forge.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
