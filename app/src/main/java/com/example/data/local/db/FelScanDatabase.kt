package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

@Database(
    entities = [HistoryEntity::class, FolderEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class FelScanDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun folderDao(): FolderDao

    suspend fun deleteFolderAtomically(folderId: String, deleteContainedItems: Boolean) {
        withTransaction {
            if (deleteContainedItems) {
                historyDao().deleteItemsInFolder(folderId)
            } else {
                historyDao().clearFolderFromItems(folderId)
            }
            folderDao().deleteById(folderId)
        }
    }

    suspend fun restoreBackupAtomically(
        folders: List<FolderEntity>,
        items: List<HistoryEntity>,
    ) {
        withTransaction {
            if (folders.isNotEmpty()) {
                folderDao().upsertAll(folders)
            }
            if (items.isNotEmpty()) {
                historyDao().upsertAll(items)
            }
        }
    }

    companion object {
        private const val DATABASE_NAME = "felscan_history.db"

        @Volatile
        private var instance: FelScanDatabase? = null

        fun getInstance(context: Context): FelScanDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FelScanDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(FelScanMigrations.MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
