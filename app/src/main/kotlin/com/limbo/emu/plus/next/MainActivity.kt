package com.limbo.emu.plus.next

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limbo.emu.plus.next.core.data.settings.AppPreferences
import com.limbo.emu.plus.next.ui.LimboNextRoot
import com.limbo.emu.plus.next.ui.theme.LimboNextTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as LimboNextApp).container
        setContent {
            val preferences by container.settingsRepository.preferences
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

            LimboNextTheme(
                themeMode = preferences.themeMode,
                useDynamicColor = preferences.useDynamicColor,
            ) {
                LimboNextRoot(
                    container = container,
                    preferences = preferences,
                )
            }
        }
    }
}
