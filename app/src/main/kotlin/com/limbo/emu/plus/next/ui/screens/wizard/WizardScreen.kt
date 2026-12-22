package com.limbo.emu.plus.next.ui.screens.wizard

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limbo.emu.plus.next.core.model.AccelMode
import com.limbo.emu.plus.next.core.model.ArchitectureCatalog
import com.limbo.emu.plus.next.core.model.BootDevice
import com.limbo.emu.plus.next.core.model.DiskFormat
import com.limbo.emu.plus.next.core.model.DisplayBackend
import com.limbo.emu.plus.next.core.model.DriveAttachment
import com.limbo.emu.plus.next.core.model.DriveBus
import com.limbo.emu.plus.next.core.model.DriveKind
import com.limbo.emu.plus.next.core.model.GuestArch
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.MouseDevice
import com.limbo.emu.plus.next.core.model.NetworkMode
import com.limbo.emu.plus.next.core.model.SoundCard
import com.limbo.emu.plus.next.core.model.UsbController
import com.limbo.emu.plus.next.core.model.VgaAdapter
import com.limbo.emu.plus.next.core.model.VmPresets
import com.limbo.emu.plus.next.core.qemu.QemuCommandBuilder
import com.limbo.emu.plus.next.ui.components.ArchBadge
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WizardScreen(
    existingMachine: MachineConfig?,
    initialPresetId: String?,
    defaultBackend: DisplayBackend,
    onSave: (MachineConfig) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val initialConfig = remember(existingMachine, initialPresetId) {
        when {
            existingMachine != null -> existingMachine
            initialPresetId != null -> VmPresets.all.find { it.id == initialPresetId }
                ?.machineConfig(UUID.randomUUID().toString(), System.currentTimeMillis())
                ?: MachineConfig(id = UUID.randomUUID().toString(), name = "New VM", displayBackend = defaultBackend)
            else -> MachineConfig(
                id = UUID.randomUUID().toString(),
                name = "New VM",
                displayBackend = defaultBackend,
            )
        }
    }

    var config by remember { mutableStateOf(initialConfig) }
    var pendingDriveKind by remember { mutableStateOf(DriveKind.HARD_DISK) }

    val safFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val label = uri.lastPathSegment?.substringAfterLast('/') ?: "image"
            val ext = label.substringAfterLast('.', "").lowercase()
            val format = when (ext) {
                "iso" -> DiskFormat.ISO
                "img", "raw", "bin" -> DiskFormat.RAW
                "vdi" -> DiskFormat.VDI
                "vhdx" -> DiskFormat.VHDX
                else -> DiskFormat.QCOW2
            }
            val newDrive = DriveAttachment(
                id = UUID.randomUUID().toString(),
                label = label,
                kind = pendingDriveKind,
                uriOrPath = uri.toString(),
                format = if (pendingDriveKind == DriveKind.CD_ROM) DiskFormat.ISO else format,
                bus = if (config.arch.family.name == "SPARC") DriveBus.IDE else DriveBus.VIRTIO,
                readOnly = pendingDriveKind == DriveKind.CD_ROM,
                isSafUri = true,
            )
            config = config.copy(drives = config.drives + newDrive)
        }
    }

    val commandPreview = remember(config) {
        QemuCommandBuilder.formatCommandLine(QemuCommandBuilder.buildArgs(config, qmpSocketPath = "/cache/qmp.sock"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existingMachine == null) "Create Virtual Machine" else "Configure VM") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = { onSave(config.copy(name = config.name.ifBlank { "Untitled VM" })) },
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (existingMachine == null) {
                item {
                    SectionCard("Quick Presets") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(VmPresets.all, key = { it.id }) { preset ->
                                Card(
                                    onClick = {
                                        config = preset.machineConfig(config.id, System.currentTimeMillis())
                                            .copy(displayBackend = config.displayBackend)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    ),
                                    modifier = Modifier.width(196.dp),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        ArchBadge(preset.arch)
                                        Spacer(Modifier.height(6.dp))
                                        Text(preset.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        Text(
                                            text = "${preset.recommendedRamMb} MiB · ${preset.recommendedCores}c",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard("Identity & Architecture") {
                    OutlinedTextField(
                        value = config.name,
                        onValueChange = { config = config.copy(name = it) },
                        label = { Text("VM Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = config.description,
                        onValueChange = { config = config.copy(description = it) },
                        label = { Text("Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    SimpleDropdown(
                        label = "Guest Architecture",
                        selected = config.arch.displayName,
                        options = GuestArch.entries.map { it.displayName },
                        onSelect = { idx ->
                            val nextArch = GuestArch.entries[idx]
                            config = config.copy(
                                arch = nextArch,
                                machineType = nextArch.defaultMachine,
                                cpuModel = nextArch.defaultCpu,
                                vga = nextArch.defaultVga,
                                nicModel = nextArch.defaultNic,
                            )
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    val machines = ArchitectureCatalog.machineTypes(config.arch)
                    SimpleDropdown(
                        label = "Machine Type",
                        selected = config.machineType,
                        options = machines,
                        onSelect = { config = config.copy(machineType = machines[it]) },
                    )
                    Spacer(Modifier.height(8.dp))
                    val cpus = ArchitectureCatalog.cpuModels(config.arch)
                    SimpleDropdown(
                        label = "CPU Model",
                        selected = config.cpuModel,
                        options = cpus,
                        onSelect = { config = config.copy(cpuModel = cpus[it]) },
                    )
                }
            }

            item {
                SectionCard("Compute & Acceleration") {
                    Text(
                        text = "CPU Cores: ${config.cpuCores}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Slider(
                        value = config.cpuCores.toFloat(),
                        onValueChange = { config = config.copy(cpuCores = it.roundToInt().coerceIn(1, 8)) },
                        valueRange = 1f..8f,
                        steps = 6,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Memory: ${config.memoryMb} MiB",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(64, 128, 256, 512, 1024, 2048, 3072, 4096, 6144).forEach { ram ->
                            FilterChip(
                                selected = config.memoryMb == ram,
                                onClick = { config = config.copy(memoryMb = ram) },
                                label = { Text(if (ram >= 1024) "${ram / 1024}G" else "${ram}M") },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SimpleDropdown(
                        label = "Accelerator",
                        selected = config.accelMode.label,
                        options = AccelMode.entries.map { it.label },
                        onSelect = { config = config.copy(accelMode = AccelMode.entries[it]) },
                    )
                }
            }

            item {
                SectionCard("Display, Audio & Input") {
                    SimpleDropdown(
                        label = "Display Backend",
                        selected = config.displayBackend.displayName,
                        options = DisplayBackend.entries.map { it.displayName },
                        onSelect = { config = config.copy(displayBackend = DisplayBackend.entries[it]) },
                    )
                    Spacer(Modifier.height(8.dp))
                    val vgas = ArchitectureCatalog.vgaOptions(config.arch)
                    SimpleDropdown(
                        label = "Graphics Adapter (VGA/GPU)",
                        selected = config.vga.label,
                        options = vgas.map { it.label },
                        onSelect = { config = config.copy(vga = vgas[it]) },
                    )
                    Spacer(Modifier.height(8.dp))
                    SimpleDropdown(
                        label = "Sound Card",
                        selected = config.soundCard.label,
                        options = SoundCard.entries.map { it.label },
                        onSelect = { config = config.copy(soundCard = SoundCard.entries[it]) },
                    )
                    Spacer(Modifier.height(8.dp))
                    SimpleDropdown(
                        label = "USB Controller",
                        selected = config.usbController.label,
                        options = UsbController.entries.map { it.label },
                        onSelect = { config = config.copy(usbController = UsbController.entries[it]) },
                    )
                    Spacer(Modifier.height(8.dp))
                    SimpleDropdown(
                        label = "Pointer Device",
                        selected = config.mouseDevice.label,
                        options = MouseDevice.entries.map { it.label },
                        onSelect = { config = config.copy(mouseDevice = MouseDevice.entries[it]) },
                    )
                }
            }

            item {
                SectionCard("Drives & Media (Scoped Storage / SAF)") {
                    if (config.drives.isEmpty()) {
                        Text(
                            text = "No drives attached yet. Pick a qcow2/raw disk or ISO via Android SAF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        config.drives.forEach { drive ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(drive.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${drive.kind.label} · ${drive.format.name} · ${drive.bus.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { config = config.copy(drives = config.drives.filterNot { it.id == drive.id }) },
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove drive")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                pendingDriveKind = DriveKind.HARD_DISK
                                safFilePicker.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Attach Disk")
                        }
                        OutlinedButton(
                            onClick = {
                                pendingDriveKind = DriveKind.CD_ROM
                                safFilePicker.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Attach ISO")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SimpleDropdown(
                        label = "Boot Order",
                        selected = config.bootDevice.label,
                        options = BootDevice.entries.map { it.label },
                        onSelect = { config = config.copy(bootDevice = BootDevice.entries[it]) },
                    )
                }
            }

            item {
                SectionCard("Network & Advanced") {
                    SimpleDropdown(
                        label = "Network Mode",
                        selected = config.networkMode.label,
                        options = NetworkMode.entries.map { it.label },
                        onSelect = { config = config.copy(networkMode = NetworkMode.entries[it]) },
                    )
                    if (config.networkMode == NetworkMode.USER) {
                        Spacer(Modifier.height(8.dp))
                        val nics = ArchitectureCatalog.nicModels(config.arch)
                        SimpleDropdown(
                            label = "NIC Model",
                            selected = config.nicModel,
                            options = nics,
                            onSelect = { config = config.copy(nicModel = nics[it]) },
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = config.hostForwardPorts,
                            onValueChange = { config = config.copy(hostForwardPorts = it) },
                            label = { Text("Host Forward Ports (e.g. 2222->22, 8080->80)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Enable QMP Control Socket")
                        Switch(
                            checked = config.enableQmp,
                            onCheckedChange = { config = config.copy(enableQmp = it) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("RTC Local Time (Windows)")
                        Switch(
                            checked = config.enableRtcLocalTime,
                            onCheckedChange = { config = config.copy(enableRtcLocalTime = it) },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = config.extraArgs,
                        onValueChange = { config = config.copy(extraArgs = it) },
                        label = { Text("Extra QEMU Arguments") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                SectionCard("Generated QEMU Command Preview") {
                    Text(
                        text = commandPreview,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEachIndexed { idx, opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = {
                        onSelect(idx)
                        expanded = false
                    },
                )
            }
        }
    }
}
