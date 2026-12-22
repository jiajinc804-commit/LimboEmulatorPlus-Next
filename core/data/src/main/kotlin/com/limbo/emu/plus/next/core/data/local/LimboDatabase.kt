package com.limbo.emu.plus.next.core.data.local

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

@Entity(tableName = "machines")
data class MachineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val arch: String,
    val configJson: String,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "disk_images")
data class DiskImageEntity(
    @PrimaryKey val id: String,
    val name: String,
    val payloadJson: String,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "snapshots")
data class SnapshotEntity(
    @PrimaryKey val id: String,
    val machineId: String,
    val name: String,
    val payloadJson: String,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "control_profiles")
data class ControlProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val payloadJson: String,
)

@Dao
interface MachineDao {
    @Query("SELECT * FROM machines ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<MachineEntity>>

    @Query("SELECT * FROM machines WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MachineEntity?

    @Query("SELECT COUNT(*) FROM machines")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MachineEntity)

    @Query("DELETE FROM machines WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DiskImageDao {
    @Query("SELECT * FROM disk_images ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<DiskImageEntity>>

    @Query("SELECT COUNT(*) FROM disk_images")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DiskImageEntity)

    @Query("DELETE FROM disk_images WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM snapshots ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<SnapshotEntity>>

    @Query("SELECT * FROM snapshots WHERE machineId = :machineId ORDER BY createdAtEpochMs DESC")
    fun observeByMachine(machineId: String): Flow<List<SnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SnapshotEntity)

    @Query("DELETE FROM snapshots WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM snapshots WHERE machineId = :machineId")
    suspend fun deleteByMachine(machineId: String)
}

@Dao
interface ControlProfileDao {
    @Query("SELECT * FROM control_profiles ORDER BY name ASC")
    fun observeAll(): Flow<List<ControlProfileEntity>>

    @Query("SELECT COUNT(*) FROM control_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ControlProfileEntity)

    @Query("DELETE FROM control_profiles WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        MachineEntity::class,
        DiskImageEntity::class,
        SnapshotEntity::class,
        ControlProfileEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LimboDatabase : RoomDatabase() {
    abstract fun machineDao(): MachineDao
    abstract fun diskImageDao(): DiskImageDao
    abstract fun snapshotDao(): SnapshotDao
    abstract fun controlProfileDao(): ControlProfileDao

    companion object {
        fun create(context: Context, dbName: String = "limbo_next.db"): LimboDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                LimboDatabase::class.java,
                dbName,
            ).build()
    }
}
