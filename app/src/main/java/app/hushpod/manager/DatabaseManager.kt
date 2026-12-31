package app.hushpod.manager

import android.content.Context
import androidx.room.Room
import app.hushpod.api.db.ALL_MIGRATIONS
import app.hushpod.api.db.AppDatabase
import java.io.File

const val DATABASE_NAME = "podiumDB"
internal const val MAX_APP_DB_VERSION = 24
internal const val MAX_AUTOMUTE_DB_VERSION = 5

class DatabaseManager {
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun build(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room
                    .databaseBuilder(
                        context = context.applicationContext,
                        klass = AppDatabase::class.java,
                        name = DATABASE_NAME
                    )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        fun getDatabaseFile(context: Context): File? {
            return context.getDatabasePath(DATABASE_NAME)
        }
    }
}
