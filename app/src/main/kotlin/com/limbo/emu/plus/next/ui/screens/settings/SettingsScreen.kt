package com.limbo.emu.plus.next.ui.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limbo.emu.plus.next.BuildConfig
import com.limbo.emu.plus.next.core.data.settings.AppPreferences
import com.limbo.emu.plus.next.core.data.settings.AppSettingsRepository
import com.limbo.emu.plus.next.core.data.settings.ThemeMode
import com.limbo.emu.plus.next.core.model.ControlProfile
import com.limbo.emu.plus.next.core.model.DisplayBackend
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    settingsRepository: AppSettingsRepository,
    nativeBridgeSummary: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val dirPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            scope.launch { settingsRepository.setStorageTreeUri(uri.toString()) }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Appearance, Scoped Storage, QEMU defaults & input mapping",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            SettingsCard("Appearance") {
                Text("Theme Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { scope.launch { settingsRepository.setThemeMode(mode) } },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Material You Dynamic Color",
                    subtitle = "Adapt accent palette from wallpaper (Android 12+)",
                    checked = preferences.useDynamicColor,
                    onChange = { scope.launch { settingsRepository.setDynamicColor(it) } },
                )
            }
        }

        item {
            SettingsCard("Storage (Scoped Storage / SAF)") {
                Text(
                    text = if (preferences.storageTreeUri.isBlank()) {
                        "No default VM workspace folder selected."
                    } else {
                        "Workspace: ${preferences.storageTreeUri}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { dirPicker.launch(null) }) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Workspace Folder")
                }
            }
        }

        item {
            SettingsCard("QEMU Engine Defaults") {
                Text("Default Display Backend", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(DisplayBackend.SDL, DisplayBackend.VNC, DisplayBackend.NOGRAPHIC).forEach { backend ->
                        FilterChip(
                            selected = preferences.defaultDisplayBackend == backend,
                            onClick = { scope.launch { settingsRepository.setDefaultBackend(backend) } },
                            label = { Text(backend.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Enable QMP Monitor by Default",
                    subtitle = "Allow live pause, reset, snapshots & telemetry",
                    checked = preferences.enableQmpByDefault,
                    onChange = { scope.launch { settingsRepository.setEnableQmpByDefault(it) } },
                )
                ToggleRow(
                    title = "Keep Screen On in Console",
                    subtitle = "Prevent sleep while a VM is running",
                    checked = preferences.keepScreenOn,
                    onChange = { scope.launch { settingsRepository.setKeepScreenOn(it) } },
                )
            }
        }

        item {
            SettingsCard("Touch Controls & Gamepad Mapping") {
                Text("Default Overlay Opacity: ${(preferences.overlayOpacity * 100).toInt()}%")
                Slider(
                    value = preferences.overlayOpacity,
                    onValueChange = { scope.launch { settingsRepository.setOverlayOpacity(it) } },
                    valueRange = 0.25f..1.0f,
                )
                ToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Vibrate on virtual key presses",
                    checked = preferences.hapticFeedback,
                    onChange = { scope.launch { settingsRepository.setHapticFeedback(it) } },
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Gamepad, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Default Gamepad Bindings", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                ControlProfile.defaultGamepadMappings().take(6).forEach { mapping ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(mapping.androidKeyCode, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "→ ${mapping.qemuKeyCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        item {
            SettingsCard("Updates & About") {
                ToggleRow(
                    title = "Auto-check GitHub Releases",
                    subtitle = "Notify when a newer version is published",
                    checked = preferences.autoCheckUpdates,
                    onChange = { scope.launch { settingsRepository.setAutoCheckUpdates(it) } },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Limbo Emulator Plus Next v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Application ID: ${BuildConfig.APPLICATION_ID}\n" +
                        "Target SDK: 36 · Min SDK: 26 · 16KB Page Size Ready\n" +
                        "Native Bridge: $nativeBridgeSummary\n" +
                        "License: GNU GPL v2.0",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
