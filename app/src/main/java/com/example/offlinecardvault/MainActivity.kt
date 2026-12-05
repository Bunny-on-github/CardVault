package com.example.offlinecardvault

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.example.offlinecardvault.ui.navigation.VaultAppRoot
import com.example.offlinecardvault.ui.theme.OfflineCardVaultTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Prevent screenshots and display in the recent-apps switcher preview.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        enableEdgeToEdge()
        val app = application as OfflineCardVaultApp
        setContent {
            OfflineCardVaultTheme {
                VaultAppRoot(container = app.container)
            }
        }
    }
}
