package com.example.offlinecardvault.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(entities = [CardEntity::class], version = 1, exportSchema = true)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao

    companion object {
        const val DATABASE_NAME = "offline_card_vault.db"

        @Volatile
        private var nativeLoaded = false

        fun ensureNativeLibraryLoaded() {
            if (!nativeLoaded) {
                synchronized(this) {
                    if (!nativeLoaded) {
                        System.loadLibrary("sqlcipher")
                        nativeLoaded = true
                    }
                }
            }
        }

        fun openEncrypted(context: Context, passphraseBytes: ByteArray): VaultDatabase {
            ensureNativeLibraryLoaded()
            val factory = SupportOpenHelperFactory(passphraseBytes.copyOf())
            return Room.databaseBuilder(
                context.applicationContext,
                VaultDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(factory)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
        }

        fun deleteDatabaseFiles(context: Context) {
            context.deleteDatabase(DATABASE_NAME)
        }
    }
}
