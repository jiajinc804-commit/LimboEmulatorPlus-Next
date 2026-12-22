package com.limbo.emu.plus.next.ui.screens.console

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limbo.emu.plus.next.core.model.ControlProfile
import com.limbo.emu.plus.next.core.model.EngineTelemetry
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.MouseInputMode
import com.limbo.emu.plus.next.core.model.VmStatus
import com.limbo.emu.plus.next.core.qemu.QemuEngine
import com.limbo.emu.plus.next.core.qemu.QmpProtocol
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsoleScreen(
    machine: MachineConfig,
    engine: QemuEngine,
    telemetry: EngineTelemetry,
    consoleLogs: List<String>,
    overlayOpacityDefault: Float,
    onCreateSnapshot: (machineId: String, name: String) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var showLogSheet by remember { mutableStateOf(false) }
    var showControlsSheet by remember { mutableStateOf(false) }
    var overlayOpacity by remember { mutableFloatStateOf(overlayOpacityDefault) }
    var showKeysBar by remember { mutableStateOf(true) }
    var showDpad by remember { mutableStateOf(false) }
    var mouseMode by remember { mutableStateOf(MouseInputMode.TRACKPAD) }
    var stickyModifiers by remember { mutableStateOf(setOf<String>()) }
    var cursorLabel by remember { mutableStateOf("Ready") }
    val defaultKeys = remember { ControlProfile.defaultTouchKeys() }

    LaunchedEffect(machine.id) {
        if (telemetry.status == VmStatus.STOPPED) {
            engine.start(machine)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B12)),
    ) {
        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E1622))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text(
                        text = machine.name,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = "${machine.arch.qemuBinary} · ${telemetry.backendName}" +
                            if (telemetry.isSimulatedBackend) " · PREVIEW" else "",
                        color = Color(0xFF7CA7C9),
                        fontSize = 11.sp,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TelemetryPill("FPS", "%.0f".format(telemetry.fps), Color(0xFF22D3EE))
                TelemetryPill("CPU", "%.0f%%".format(telemetry.guestCpuPercent), Color(0xFF4ADE80))
                TelemetryPill("RAM", "${telemetry.hostRamUsedMb}M", Color(0xFFFBBF24))
            }
        }

        // Main Display Viewport (Trackpad / Direct Touch)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF04070C))
                .pointerInput(mouseMode) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        cursorLabel = if (mouseMode == MouseInputMode.TRACKPAD) {
                            "Move dx=${dragAmount.x.toInt()} dy=${dragAmount.y.toInt()}"
                        } else {
                            "Touch x=${change.position.x.toInt()} y=${change.position.y.toInt()}"
                        }
                        scope.launch {
                            engine.sendMouseMove(
                                dx = if (mouseMode == MouseInputMode.TRACKPAD) dragAmount.x else change.position.x,
                                dy = if (mouseMode == MouseInputMode.TRACKPAD) dragAmount.y else change.position.y,
                                isAbsolute = mouseMode == MouseInputMode.DIRECT_TOUCH,
                            )
                        }
                    }
                }
                .pointerInput(mouseMode) {
                    detectTapGestures(
                        onTap = {
                            cursorLabel = "Left Click"
                            scope.launch { engine.sendMouseClick(1) }
                        },
                        onLongPress = {
                            cursorLabel = "Right Click"
                            scope.launch { engine.sendMouseClick(3) }
                        },
                    )
                },
        ) {
            // Simulated BIOS / Framebuffer console output
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0B1320).copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF1F3249), RoundedCornerShape(12.dp)),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "QEMU Framebuffer (${machine.vga.qemuValue}) · ${machine.memoryMb} MiB · ${machine.cpuCores} Cores",
                            color = Color(0xFF67E8F9),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        consoleLogs.takeLast(8).forEach { line ->
                            Text(
                                text = line,
                                color = Color(0xFFD1E3F5),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 2,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pointer: ${mouseMode.label} · Last event: $cursorLabel · Up ${telemetry.uptimeSeconds}s",
                            color = Color(0xFF7CA7C9),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                        )
                    }
                }
            }

            // Optional floating Virtual D-Pad
            if (showDpad) {
                VirtualDpad(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                        .alpha(overlayOpacity),
                    onKey = { code -> scope.launch { engine.sendKey(code) } },
                )
            }

            // Mouse quick buttons on bottom-right
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .alpha(overlayOpacity),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickKeyChip("LMB") { scope.launch { engine.sendMouseClick(1) } }
                QuickKeyChip("RMB") { scope.launch { engine.sendMouseClick(3) } }
            }
        }

        // Quick-keys overlay bar
        if (showKeysBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E1622))
                    .alpha(overlayOpacity.coerceAtLeast(0.55f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                defaultKeys.forEach { binding ->
                    val isActive = binding.qemuKeyCode in stickyModifiers
                    QuickKeyChip(
                        label = binding.label,
                        highlighted = isActive,
                    ) {
                        if (binding.isSticky) {
                            stickyModifiers = if (isActive) {
                                stickyModifiers - binding.qemuKeyCode
                            } else {
                                stickyModifiers + binding.qemuKeyCode
                            }
                        } else {
                            scope.launch {
                                engine.sendKey(binding.qemuKeyCode)
                                stickyModifiers = emptySet()
                            }
                        }
                    }
                }
            }
        }

        // Bottom control bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF101B2B))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    scope.launch {
                        if (telemetry.status == VmStatus.RUNNING) engine.pause() else engine.resume()
                    }
                },
            ) {
                Icon(
                    imageVector = if (telemetry.status == VmStatus.RUNNING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Pause/Resume",
                    tint = Color(0xFF67E8F9),
                )
            }
            IconButton(onClick = { scope.launch { engine.reset() } }) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset", tint = Color.White)
            }
            IconButton(
                onClick = {
                    val tag = "snap_${System.currentTimeMillis() / 1000}"
                    scope.launch { engine.executeQmp(QmpProtocol.saveSnapshot(tag)) }
                    onCreateSnapshot(machine.id, tag)
                },
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = "Quick Snapshot", tint = Color.White)
            }
            IconButton(onClick = { showLogSheet = true }) {
                Icon(Icons.Rounded.Terminal, contentDescription = "QMP & Logs", tint = Color.White)
            }
            IconButton(onClick = { showControlsSheet = true }) {
                Icon(Icons.Rounded.Tune, contentDescription = "Control Settings", tint = Color.White)
            }
            IconButton(
                onClick = {
                    scope.launch {
                        engine.stop()
                        onBack()
                    }
                },
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = "Stop VM", tint = Color(0xFFF87171))
            }
        }
    }

    if (showLogSheet) {
        ModalBottomSheet(onDismissRequest = { showLogSheet = false }) {
            QmpAndLogSheet(
                logs = consoleLogs,
                onSendQmp = { cmd -> scope.launch { engine.executeQmp(cmd) } },
            )
        }
    }

    if (showControlsSheet) {
        ModalBottomSheet(onDismissRequest = { showControlsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Overlay & Input Settings", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MouseInputMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mouseMode == mode,
                            onClick = { mouseMode = mode },
                            label = { Text(mode.label.substringBefore(" ")) },
                            leadingIcon = { Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Show Quick Keys Bar")
                    Switch(checked = showKeysBar, onCheckedChange = { showKeysBar = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Show Virtual D-Pad")
                    Switch(checked = showDpad, onCheckedChange = { showDpad = it })
                }
                Text("Overlay Opacity: ${(overlayOpacity * 100).toInt()}%")
                Slider(
                    value = overlayOpacity,
                    onValueChange = { overlayOpacity = it },
                    valueRange = 0.25f..1.0f,
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TelemetryPill(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            text = "$label $value",
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun QuickKeyChip(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) Color(0xFF00C2D1) else Color(0xFF1E2B3D),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (highlighted) Color(0xFF062026) else Color(0xFFE5EEF8),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun VirtualDpad(
    modifier: Modifier = Modifier,
    onKey: (String) -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DpadButton(Icons.Rounded.KeyboardArrowUp) { onKey("up") }
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            DpadButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft) { onKey("left") }
            DpadButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onKey("right") }
        }
        DpadButton(Icons.Rounded.KeyboardArrowDown) { onKey("down") }
    }
}

@Composable
private fun DpadButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF1D2C42),
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White)
        }
    }
}

@Composable
private fun QmpAndLogSheet(
    logs: List<String>,
    onSendQmp: (String) -> Unit,
) {
    var qmpInput by remember { mutableStateOf(QmpProtocol.queryStatus()) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text("QMP Monitor & Console Logs", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = qmpInput,
                onValueChange = { qmpInput = it },
                label = { Text("QMP JSON Command") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onSendQmp(qmpInput) }) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send QMP")
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0B111A))
                .padding(10.dp),
        ) {
            items(logs.reversed()) { line ->
                Text(
                    text = line,
                    color = Color(0xFFCDE3F5),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
