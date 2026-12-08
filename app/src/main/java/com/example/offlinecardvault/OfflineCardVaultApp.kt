package com.example.offlinecardvault

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.offlinecardvault.audio.AndroidVaultSoundEffects
import com.example.offlinecardvault.audio.SoundEffectsPlayer
import com.example.offlinecardvault.data.EncryptedCardRepository
import com.example.offlinecardvault.data.VaultDatabase
import com.example.offlinecardvault.security.CryptoManager
import com.example.offlinecardvault.security.SharedPreferencesAuthStore
import com.example.offlinecardvault.security.VaultAuthManager
import com.example.offlinecardvault.security.VaultSessionManager
import com.example.offlinecardvault.ui.common.BiometricHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val cryptoManager = CryptoManager()
    val authStore = SharedPreferencesAuthStore(appContext)
    val authManager = VaultAuthManager(
        store = authStore,
        hardwareWrapper = cryptoManager
    )
    val soundEffects: SoundEffectsPlayer = AndroidVaultSoundEffects(
        context = appContext,
        initialEnabled = authStore.load().soundEffectsEnabled
    )

    lateinit var cardRepository: EncryptedCardRepository
        private set

    val sessionManager = VaultSessionManager(
        authManager = authManager,
        onSessionLocked = {
            if (::cardRepository.isInitialized) {
                cardRepository.closeAndClearState()
            }
        }
    )

    init {
        cardRepository = EncryptedCardRepository(
            databaseProvider = { dbKey ->
                val useRawKeyMode = authStore.load().sqlcipherRawKeyMode
                VaultDatabase.openEncrypted(appContext, dbKey, useRawKeyMode = useRawKeyMode)
            },
            databaseDeleter = { VaultDatabase.deleteDatabaseFiles(appContext) },
            payloadCipher = cryptoManager
        )
    }

    val isBiometricAvailable: () -> Boolean = {
        BiometricHelper.isStrongBiometricAvailable(appContext)
    }
}

class OfflineCardVaultApp : Application() {

    lateinit var container: AppContainer
        private set

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                container.sessionManager.onScreenLocked()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Preload native SQLCipher library off the main thread so vault unlock is immediate.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                VaultDatabase.ensureNativeLibraryLoaded()
            } catch (_: UnsatisfiedLinkError) {
                // Ignored in JVM unit test environments without Android native libraries.
            }
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                container.sessionManager.onAppBackgrounded()
            }

            override fun onStart(owner: LifecycleOwner) {
                container.sessionManager.onAppForegrounded()
            }
        })

        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        registerReceiver(screenOffReceiver, filter)
    }
}
