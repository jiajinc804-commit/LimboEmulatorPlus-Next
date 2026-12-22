package com.limbo.emu.plus.next.ui.screens.home

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limbo.emu.plus.next.core.model.ArchFamily
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.VmStatus
import com.limbo.emu.plus.next.ui.components.ArchBadge
import com.limbo.emu.plus.next.ui.components.SpecChip
import com.limbo.emu.plus.next.ui.components.StatusPill

@Composable
fun HomeScreen(
    machines: List<MachineConfig>,
    activeMachineId: String?,
    activeStatus: VmStatus,
    onCreateVm: () -> Unit,
    onEditVm: (String) -> Unit,
    onLaunchVm: (String) -> Unit,
    onCloneVm: (MachineConfig) -> Unit,
    onDeleteVm: (String) -> Unit,
    onExportJson: (MachineConfig) -> String,
    onImportJson: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFamily by remember { mutableStateOf<ArchFamily?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<MachineConfig?>(null) }

    val filtered = remember(machines, searchQuery, selectedFamily) {
        machines.filter { vm ->
            val matchesFamily = selectedFamily == null || vm.arch.family == selectedFamily
            val matchesQuery = searchQuery.isBlank() ||
                vm.name.contains(searchQuery, ignoreCase = true) ||
                vm.arch.displayName.contains(searchQuery, ignoreCase = true) ||
                vm.description.contains(searchQuery, ignoreCase = true)
            matchesFamily && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Limbo Plus Next",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "${machines.size} virtual machines · Multi-Arch QEMU",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showImportDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = "Import VM JSON",
                    )
                }
            }
        }

        // Quick architecture stats banner
        item {
            SummaryStrip(
                totalVms = machines.size,
                runningCount = if (activeStatus == VmStatus.RUNNING || activeStatus == VmStatus.PAUSED) 1 else 0,
                archCount = machines.map { it.arch.family }.distinct().size,
            )
        }

        // Search bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search VMs or architectures...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Architecture family filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedFamily == null,
                        onClick = { selectedFamily = null },
                        label = { Text("All (${machines.size})") },
                    )
                }
                items(ArchFamily.entries) { family ->
                    val count = machines.count { it.arch.family == family }
                    FilterChip(
                        selected = selectedFamily == family,
                        onClick = { selectedFamily = if (selectedFamily == family) null else family },
                        label = { Text("${family.label} ($count)") },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (machines.isEmpty()) "No virtual machines yet" else "No matching VMs",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Create a VM from curated x86, ARM, PowerPC, or SPARC presets.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onCreateVm) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create VM")
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { vm ->
                val displayStatus = if (vm.id == activeMachineId) activeStatus else VmStatus.STOPPED
                MachineCard(
                    vm = vm,
                    status = displayStatus,
                    onLaunch = { onLaunchVm(vm.id) },
                    onEdit = { onEditVm(vm.id) },
                    onClone = { onCloneVm(vm) },
                    onExportShare = {
                        val jsonText = onExportJson(vm)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "${vm.name}.limbo.json")
                            putExtra(Intent.EXTRA_TEXT, jsonText)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Export VM Config"))
                    },
                    onDelete = { pendingDelete = vm },
                )
            }
        }
    }

    if (showImportDialog) {
        ImportVmJsonDialog(
            onDismiss = { showImportDialog = false },
            onImport = { json ->
                onImportJson(json)
                showImportDialog = false
            },
        )
    }

    pendingDelete?.let { vm ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete \"${vm.name}\"?") },
            text = { Text("This removes the VM configuration and associated snapshot records. External SAF disk images remain untouched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteVm(vm.id)
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SummaryStrip(totalVms: Int, runningCount: Int, archCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatTile("Machines", totalVms.toString(), Modifier.weight(1f))
        StatTile("Active", runningCount.toString(), Modifier.weight(1f))
        StatTile("Arch Families", archCount.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MachineCard(
    vm: MachineConfig,
    status: VmStatus,
    onLaunch: () -> Unit,
    onEdit: () -> Unit,
    onClone: () -> Unit,
    onExportShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ArchBadge(vm.arch)
                        StatusPill(status)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = vm.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (vm.description.isNotBlank()) {
                        Text(
                            text = vm.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Settings") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Clone VM") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onClone()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Export / Share JSON") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onExportShare()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SpecChip("${vm.cpuCores} cores · ${vm.cpuModel}", Icons.Rounded.Speed)
                SpecChip("${vm.memoryMb} MiB", Icons.Rounded.Memory)
                SpecChip("${vm.drives.size} drives", Icons.Rounded.Storage)
                SpecChip(vm.displayBackend.name)
                SpecChip(vm.vga.qemuValue)
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onLaunch,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (status == VmStatus.RUNNING || status == VmStatus.PAUSED) "Open Console" else "Launch")
                }
                TextButton(onClick = onEdit) {
                    Text("Configure")
                }
            }
        }
    }
}

@Composable
private fun ImportVmJsonDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    var jsonText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import VM Config (JSON)") },
        text = {
            OutlinedTextField(
                value = jsonText,
                onValueChange = { jsonText = it },
                placeholder = { Text("Paste exported MachineConfig JSON here...") },
                minLines = 6,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onImport(jsonText) },
                enabled = jsonText.isNotBlank(),
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
