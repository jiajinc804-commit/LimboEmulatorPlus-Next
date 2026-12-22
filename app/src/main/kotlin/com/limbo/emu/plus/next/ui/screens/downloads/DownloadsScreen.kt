package com.limbo.emu.plus.next.ui.screens.downloads

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limbo.emu.plus.next.BuildConfig
import com.limbo.emu.plus.next.core.data.repository.DefaultDownloadCatalog
import com.limbo.emu.plus.next.core.data.repository.UpdateCheckerService
import com.limbo.emu.plus.next.core.model.ArchFamily
import com.limbo.emu.plus.next.core.model.UpdateCheckResult
import com.limbo.emu.plus.next.core.model.VmPresets
import com.limbo.emu.plus.next.ui.components.ArchBadge
import com.limbo.emu.plus.next.ui.components.SpecChip
import kotlinx.coroutines.launch

@Composable
fun DownloadsScreen(
    updateChecker: UpdateCheckerService,
    onCreateFromPreset: (presetId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedFamily by remember { mutableStateOf<ArchFamily?>(null) }
    var isChecking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }

    val catalog = remember(selectedFamily) {
        DefaultDownloadCatalog.items.filter { selectedFamily == null || it.arch.family == selectedFamily }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Downloads & Presets", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Open-source OS images, disk templates & GitHub update checker",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Update Checker Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("App Updates", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Current: v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        OutlinedButton(
                            enabled = !isChecking,
                            onClick = {
                                scope.launch {
                                    isChecking = true
                                    updateError = null
                                    updateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                                        .onSuccess { updateResult = it }
                                        .onFailure { updateError = it.message ?: "Unable to check updates" }
                                    isChecking = false
                                }
                            },
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Check")
                            }
                        }
                    }
                    updateResult?.let { res ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (res.hasUpdate) {
                                "Update available: v${res.latestVersion}"
                            } else {
                                res.releaseNotes.ifBlank { "You are up to date." }
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    updateError?.let { err ->
                        Spacer(Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Preset selector section
        item {
            Text(
                text = "One-Tap VM Templates",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(VmPresets.all, key = { it.id }) { preset ->
                    Card(
                        modifier = Modifier.width(210.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            ArchBadge(preset.arch)
                            Spacer(Modifier.height(6.dp))
                            Text(preset.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                text = "${preset.recommendedRamMb} MiB · ${preset.recommendedCores}c · ${preset.recommendedDiskGb}G",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onCreateFromPreset(preset.id) },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 8.dp),
                            ) {
                                Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Use Template")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Open-Source OS & Image Links",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedFamily == null,
                        onClick = { selectedFamily = null },
                        label = { Text("All") },
                    )
                }
                items(ArchFamily.entries) { family ->
                    FilterChip(
                        selected = selectedFamily == family,
                        onClick = { selectedFamily = if (selectedFamily == family) null else family },
                        label = { Text(family.label) },
                    )
                }
            }
        }

        items(catalog, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArchBadge(item.arch)
                        SpecChip(item.sizeLabel)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("${item.title} (${item.version})", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SpecChip(item.license)
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.downloadUrl))
                                context.startActivity(intent)
                            },
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Official Source")
                        }
                    }
                }
            }
        }
    }
}
