package com.limbo.emu.plus.next.ui.screens.storage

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limbo.emu.plus.next.core.model.DiskFormat
import com.limbo.emu.plus.next.core.model.DiskImageInfo
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.SnapshotInfo
import com.limbo.emu.plus.next.core.qemu.Qcow2Planner
import com.limbo.emu.plus.next.ui.components.SpecChip
import java.util.UUID

@Composable
fun StorageScreen(
    disks: List<DiskImageInfo>,
    snapshots: List<SnapshotInfo>,
    machines: List<MachineConfig>,
    onAddDisk: (DiskImageInfo) -> Unit,
    onDeleteDisk: (String) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onLaunchWithSnapshot: (machineId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var previewCommand by remember { mutableStateOf<String?>(null) }

    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "imported.qcow2"
            val ext = name.substringAfterLast('.', "").lowercase()
            val fmt = when (ext) {
                "iso" -> DiskFormat.ISO
                "img", "raw" -> DiskFormat.RAW
                "vdi" -> DiskFormat.VDI
                "vhdx" -> DiskFormat.VHDX
                else -> DiskFormat.QCOW2
            }
            onAddDisk(
                DiskImageInfo(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    format = fmt,
                    virtualSizeGb = 0,
                    actualSizeMb = 0,
                    uriOrPath = uri.toString(),
                    isSafUri = true,
                    filesystemHint = "Imported via SAF",
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Storage & Snapshots", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "QCOW2 disks, partitioned FAT32 templates, SAF media & snapshots",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("Disks (${disks.size})") }
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("Snapshots (${snapshots.size})") }
            }
        }

        if (activeTab == 0) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New QCOW2")
                    }
                    OutlinedButton(
                        onClick = { importPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import SAF")
                    }
                }
            }

            items(disks, key = { it.id }) { disk ->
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(disk.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = disk.filesystemHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteDisk(disk.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete disk")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SpecChip(disk.format.name)
                            if (disk.virtualSizeGb > 0) SpecChip("${disk.virtualSizeGb} GB virtual")
                            if (disk.isPartitionedTemplate) SpecChip("Partitioned Template")
                            if (disk.isSafUri) SpecChip("SAF URI")
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                val size = if (disk.virtualSizeGb > 0) disk.virtualSizeGb else 16
                                val resizeCmd = Qcow2Planner.buildResizeArgs(disk.uriOrPath, size + 8).joinToString(" ")
                                val createCmd = Qcow2Planner.buildCreateArgs(disk.uriOrPath, size, disk.format.qemuFormat).joinToString(" ")
                                previewCommand = "Create:\n$createCmd\n\nResize (+8G):\n$resizeCmd"
                            },
                        ) {
                            Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("View qemu-img Plan")
                        }
                    }
                }
            }
        } else {
            if (snapshots.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No snapshots recorded", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Use the camera button inside the VM Console to capture quick snapshots.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(snapshots, key = { it.id }) { snap ->
                    val vmName = machines.find { it.id == snap.machineId }?.name ?: "Unknown VM"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("VM: $vmName", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row {
                                IconButton(onClick = { onLaunchWithSnapshot(snap.machineId) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Resume VM")
                                }
                                IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete snapshot")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateDiskDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { disk ->
                onAddDisk(disk)
                showCreateDialog = false
            },
        )
    }

    previewCommand?.let { cmd ->
        AlertDialog(
            onDismissRequest = { previewCommand = null },
            title = { Text("qemu-img Command Plan") },
            text = {
                Text(
                    text = cmd,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            },
            confirmButton = {
                TextButton(onClick = { previewCommand = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun CreateDiskDialog(
    onDismiss: () -> Unit,
    onCreate: (DiskImageInfo) -> Unit,
) {
    var name by remember { mutableStateOf("disk-${System.currentTimeMillis() % 10000}.qcow2") }
    var sizeGb by remember { mutableIntStateOf(16) }
    var usePartitionedTemplate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Virtual Disk Spec") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Filename") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Virtual Size (GB)", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Qcow2Planner.partitionedTemplateSizesGb) { size ->
                        FilterChip(
                            selected = sizeGb == size,
                            onClick = { sizeGb = size },
                            label = { Text("${size}G") },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Partitioned FAT32 Template", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = usePartitionedTemplate, onCheckedChange = { usePartitionedTemplate = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalName = if (name.endsWith(".qcow2")) name else "$name.qcow2"
                    onCreate(
                        DiskImageInfo(
                            id = UUID.randomUUID().toString(),
                            name = finalName,
                            format = DiskFormat.QCOW2,
                            virtualSizeGb = sizeGb,
                            actualSizeMb = 1,
                            uriOrPath = "app://disks/$finalName",
                            isPartitionedTemplate = usePartitionedTemplate,
                            filesystemHint = if (usePartitionedTemplate) "FAT32 Partitioned Template" else "Sparse QCOW2 (Unformatted)",
                            createdAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                },
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
