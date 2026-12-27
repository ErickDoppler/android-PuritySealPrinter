package com.example.puritysealprinter.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * A stored seal. Rows with [saved] false are the automatic history and are
 * trimmed; saved and favourite rows stay until deleted.
 */
@Entity(tableName = "seals")
data class SealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** The document in its markup form. */
    val text: String,
    val category: String,
    val seed: Long?,
    val favourite: Boolean = false,
    val saved: Boolean = false,
    val edited: Boolean = false,
    val updatedAt: Long,
)

@Dao
interface SealDao {
    @Query("SELECT * FROM seals ORDER BY updatedAt DESC, id DESC")
    fun all(): Flow<List<SealEntity>>

    @Query("SELECT * FROM seals WHERE id = :id")
    suspend fun byId(id: Long): SealEntity?

    @Insert
    suspend fun insert(seal: SealEntity): Long

    @Query("UPDATE seals SET title = :title, text = :text, saved = 1, edited = :edited, updatedAt = :now WHERE id = :id")
    suspend fun overwrite(id: Long, title: String, text: String, edited: Boolean, now: Long): Int

    @Query("UPDATE seals SET favourite = :favourite WHERE id = :id")
    suspend fun setFavourite(id: Long, favourite: Boolean)

    @Query("DELETE FROM seals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        "DELETE FROM seals WHERE saved = 0 AND favourite = 0 AND id NOT IN " +
            "(SELECT id FROM seals WHERE saved = 0 AND favourite = 0 ORDER BY updatedAt DESC, id DESC LIMIT :keep)",
    )
    suspend fun trimHistory(keep: Int)
}

@Database(entities = [SealEntity::class], version = 1, exportSchema = false)
abstract class SealDatabase : RoomDatabase() {
    abstract fun seals(): SealDao

    companion object {
        fun open(context: Context): SealDatabase =
            Room.databaseBuilder(context, SealDatabase::class.java, "seals.db").build()
    }
}
