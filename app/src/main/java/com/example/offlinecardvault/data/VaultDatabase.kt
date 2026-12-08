package com.example.offlinecardvault.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.offlinecardvault.security.wipe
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

        /**
         * Opens the SQLCipher-encrypted Room database in WAL mode.
         *
         * When [useRawKeyMode] is true (fresh vaults keyed by a 256-bit uniform random secret),
         * supplies SQLCipher's `x'<64-hex>'` raw key format so SQLCipher skips redundant
         * 256,000-iteration PBKDF2 on every unlock while retaining full 256-bit AES encryption.
         */
        fun openEncrypted(
            context: Context,
            passphraseBytes: ByteArray,
            useRawKeyMode: Boolean = false
        ): VaultDatabase {
            ensureNativeLibraryLoaded()
            val canUseRawHex = useRawKeyMode && passphraseBytes.size == 32
            val keyMaterial = if (canUseRawHex) {
                toSqlCipherRawHexBytes(passphraseBytes)
            } else {
                passphraseBytes.copyOf()
            }
            val factory = SupportOpenHelperFactory(keyMaterial, null, true)
            return Room.databaseBuilder(
                context.applicationContext,
                VaultDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(factory)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
        }

        private fun toSqlCipherRawHexBytes(key: ByteArray): ByteArray {
            val hexChars = "0123456789abcdef"
            val chars = CharArray(3 + key.size * 2)
            chars[0] = 'x'
            chars[1] = '\''
            var pos = 2
            for (b in key) {
                val v = b.toInt() and 0xFF
                chars[pos++] = hexChars[v ushr 4]
                chars[pos++] = hexChars[v and 0x0F]
            }
            chars[pos] = '\''
            val bytes = String(chars).toByteArray(Charsets.US_ASCII)
            chars.fill('\u0000')
            return bytes
        }

        fun deleteDatabaseFiles(context: Context) {
            context.deleteDatabase(DATABASE_NAME)
        }
    }
}
