package com.example.offlinecardvault

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.offlinecardvault.data.CardEntity
import com.example.offlinecardvault.data.VaultDatabase
import com.example.offlinecardvault.security.CryptoManager
import com.example.offlinecardvault.security.PinKdf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CryptoAndAuthInstrumentedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun cleanup() {
        VaultDatabase.deleteDatabaseFiles(context)
        CryptoManager().deleteAllVaultKeys()
    }

    @Test
    fun manifestHasNoInternetPermissionAndBackupsAreDisabled() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse(permissions.contains(Manifest.permission.INTERNET))
        assertFalse(permissions.contains(Manifest.permission.ACCESS_NETWORK_STATE))

        val appInfo = context.applicationInfo
        assertTrue((appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) == 0)
    }

    @Test
    fun keystoreAesGcmEncryptsWithUniqueIvAndRejectsTampering() {
        val crypto = CryptoManager()
        val plaintext = "Synthetic card payload".toByteArray(Charsets.UTF_8)
        val aad = "OCV|v1|1700000000000".toByteArray(Charsets.UTF_8)

        val enc1 = crypto.encrypt(plaintext, aad)
        val enc2 = crypto.encrypt(plaintext, aad)

        assertFalse(enc1.iv.contentEquals(enc2.iv))
        assertFalse(enc1.ciphertext.contentEquals(enc2.ciphertext))
        assertArrayEquals(plaintext, crypto.decrypt(enc1, aad))

        val wrongAad = "OCV|v1|1700000000001".toByteArray(Charsets.UTF_8)
        var failedOnWrongAad = false
        try {
            crypto.decrypt(enc1, wrongAad)
        } catch (_: Exception) {
            failedOnWrongAad = true
        }
        assertTrue(failedOnWrongAad)
    }

    @Test
    fun sqlCipherDatabaseRejectsWrongPassphrase() = runBlocking {
        val dbKey = PinKdf.generateVaultDbKey()
        val wrongKey = PinKdf.generateVaultDbKey()

        val db = VaultDatabase.openEncrypted(context, dbKey.copyOf())
        db.cardDao().insert(
            CardEntity(
                encryptedPayload = byteArrayOf(1, 2, 3, 4),
                iv = ByteArray(12) { 9 },
                createdAtEpochMillis = 12345L
            )
        )
        db.close()

        var failedWrongKey = false
        try {
            val badDb = VaultDatabase.openEncrypted(context, wrongKey)
            badDb.cardDao().getById(1L)
            badDb.close()
        } catch (_: Exception) {
            failedWrongKey = true
        }
        assertTrue(failedWrongKey)
    }
}
