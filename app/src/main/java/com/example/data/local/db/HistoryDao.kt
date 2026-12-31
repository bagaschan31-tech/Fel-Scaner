package com.example.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.example.model.HistoryDateRangeFilter
import com.example.model.HistoryFolderFilter
import com.example.model.HistoryQuery
import com.example.model.HistorySortOrder
import com.example.model.HistorySource
import com.example.model.HistorySourceFilter
import com.example.model.HistoryTypeFilter
import kotlinx.coroutines.flow.Flow

data class HistoryAggregateTuple(
    @ColumnInfo(name = "total_count")
    val totalCount: Int,
    @ColumnInfo(name = "favorite_count")
    val favoriteCount: Int,
    @ColumnInfo(name = "total_chars")
    val totalChars: Long,
)

@Dao
interface HistoryDao {

    @RawQuery(observedEntities = [HistoryEntity::class])
    fun observeFilteredPaged(query: SupportSQLiteQuery): Flow<List<HistoryEntity>>

    @RawQuery(observedEntities = [HistoryEntity::class])
    fun observeFilteredCount(query: SupportSQLiteQuery): Flow<Int>

    @RawQuery
    suspend fun queryPagedOnce(query: SupportSQLiteQuery): List<HistoryEntity>

    @Query(
        "SELECT COUNT(*) AS total_count, " +
            "COALESCE(SUM(CASE WHEN is_favorite = 1 THEN 1 ELSE 0 END), 0) AS favorite_count, " +
            "COALESCE(SUM(LENGTH(content) + LENGTH(notes) + LENGTH(category_label) + 96), 0) AS total_chars " +
            "FROM history_items"
    )
    fun observeStorageAggregate(): Flow<HistoryAggregateTuple>

    @Query("SELECT * FROM history_items ORDER BY created_at_epoch_ms DESC")
    suspend fun getAllSnapshot(): List<HistoryEntity>

    @Query("SELECT * FROM history_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HistoryEntity?

    @Query("SELECT id FROM history_items")
    suspend fun getAllIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: HistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<HistoryEntity>)

    @Query("UPDATE history_items SET is_favorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE history_items SET is_favorite = :isFavorite WHERE id IN (:ids)")
    suspend fun setFavoriteBulk(ids: List<String>, isFavorite: Boolean)

    @Query("UPDATE history_items SET notes = :notes WHERE id = :id")
    suspend fun updateNotes(id: String, notes: String)

    @Query("UPDATE history_items SET folder_id = :folderId WHERE id IN (:ids)")
    suspend fun moveItemsToFolder(ids: List<String>, folderId: String?)

    @Query("UPDATE history_items SET folder_id = NULL WHERE folder_id = :folderId")
    suspend fun clearFolderFromItems(folderId: String)

    @Query("DELETE FROM history_items WHERE folder_id = :folderId")
    suspend fun deleteItemsInFolder(folderId: String)

    @Query("DELETE FROM history_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM history_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM history_items")
    suspend fun deleteAll()

    @Query("DELETE FROM history_items WHERE created_at_epoch_ms < :cutoffEpochMs AND is_favorite = 0")
    suspend fun deleteNonFavoriteOlderThan(cutoffEpochMs: Long): Int

    @Query("DELETE FROM history_items WHERE created_at_epoch_ms < :cutoffEpochMs")
    suspend fun deleteAllOlderThan(cutoffEpochMs: Long): Int

    @Query(
        "DELETE FROM history_items WHERE id NOT IN (" +
            "SELECT id FROM history_items ORDER BY created_at_epoch_ms DESC LIMIT :maxRecords" +
            ")"
    )
    suspend fun trimToMaxRecords(maxRecords: Int): Int
}

@Dao
interface FolderDao {

    @Query("SELECT * FROM history_folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM history_folders ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllFoldersOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Query("UPDATE history_folders SET name = :newName WHERE id = :folderId")
    suspend fun rename(folderId: String, newName: String)

    @Query("DELETE FROM history_folders WHERE id = :folderId")
    suspend fun deleteById(folderId: String)

    @Query("DELETE FROM history_folders")
    suspend fun deleteAll()
}

object HistorySqlQueryBuilder {

    fun buildPagedItemsQuery(
        query: HistoryQuery,
        limit: Int = query.loadedLimit.coerceAtLeast(1),
        offset: Int = 0,
    ): SupportSQLiteQuery {
        val (whereClause, args) = buildWhere(query)
        val orderBy = when (query.sortOrder) {
            HistorySortOrder.NEWEST -> "ORDER BY created_at_epoch_ms DESC, rowid DESC"
            HistorySortOrder.OLDEST -> "ORDER BY created_at_epoch_ms ASC, rowid ASC"
            HistorySortOrder.ALPHA_ASC -> "ORDER BY LOWER(content) ASC, created_at_epoch_ms DESC"
            HistorySortOrder.ALPHA_DESC -> "ORDER BY LOWER(content) DESC, created_at_epoch_ms DESC"
        }
        val sql = "SELECT * FROM history_items $whereClause $orderBy LIMIT ? OFFSET ?"
        val finalArgs = args + listOf(limit, offset.coerceAtLeast(0))
        return SimpleSQLiteQuery(sql, finalArgs.toTypedArray())
    }

    fun buildCountQuery(query: HistoryQuery): SupportSQLiteQuery {
        val (whereClause, args) = buildWhere(query)
        val sql = "SELECT COUNT(*) FROM history_items $whereClause"
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    private fun buildWhere(query: HistoryQuery): Pair<String, List<Any>> {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any>()

        val q = query.searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            val pattern = "%$q%"
            clauses += "(LOWER(content) LIKE ? OR LOWER(notes) LIKE ? OR LOWER(category_label) LIKE ?)"
            args += pattern
            args += pattern
            args += pattern
        }

        if (query.specificFormat != null) {
            clauses += "detailed_format = ?"
            args += query.specificFormat.name
        } else {
            when (query.typeFilter) {
                HistoryTypeFilter.ALL -> Unit
                HistoryTypeFilter.QR_ONLY -> {
                    clauses += "format = ?"
                    args += "QR_CODE"
                }
                HistoryTypeFilter.BARCODE_ONLY -> {
                    clauses += "format = ?"
                    args += "BARCODE"
                }
            }
        }

        when (query.sourceFilter) {
            HistorySourceFilter.ALL -> Unit
            HistorySourceFilter.CAMERA -> {
                clauses += "source = ?"
                args += HistorySource.CAMERA.name
            }
            HistorySourceFilter.GALLERY -> {
                clauses += "source = ?"
                args += HistorySource.GALLERY.name
            }
            HistorySourceFilter.CONTINUOUS -> {
                clauses += "source = ?"
                args += HistorySource.CONTINUOUS.name
            }
            HistorySourceFilter.BATCH -> {
                clauses += "(source = ? OR source = ?)"
                args += HistorySource.BATCH_CAMERA.name
                args += HistorySource.BATCH_IMAGE.name
            }
        }

        val now = query.referenceNowEpochMs
        val dayMs = 86_400_000L
        when (query.dateRange) {
            HistoryDateRangeFilter.ALL_TIME -> Unit
            HistoryDateRangeFilter.TODAY -> {
                clauses += "created_at_epoch_ms >= ?"
                args += (now - dayMs)
            }
            HistoryDateRangeFilter.LAST_7_DAYS -> {
                clauses += "created_at_epoch_ms >= ?"
                args += (now - 7L * dayMs)
            }
            HistoryDateRangeFilter.LAST_30_DAYS -> {
                clauses += "created_at_epoch_ms >= ?"
                args += (now - 30L * dayMs)
            }
        }

        if (query.favoritesOnly) {
            clauses += "is_favorite = 1"
        }

        when (val folder = query.folderFilter) {
            HistoryFolderFilter.All -> Unit
            HistoryFolderFilter.Unfiled -> clauses += "folder_id IS NULL"
            is HistoryFolderFilter.Folder -> {
                clauses += "folder_id = ?"
                args += folder.folderId
            }
        }

        val where = if (clauses.isEmpty()) "" else "WHERE ${clauses.joinToString(" AND ")}"
        return where to args
    }
}
