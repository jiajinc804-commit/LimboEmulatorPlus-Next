package com.limbo.emu.plus.next.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.limbo.emu.plus.next.core.data.settings.AppPreferences
import com.limbo.emu.plus.next.core.model.SnapshotInfo
import com.limbo.emu.plus.next.di.AppContainer
import com.limbo.emu.plus.next.ui.navigation.Routes
import com.limbo.emu.plus.next.ui.navigation.TopDestination
import com.limbo.emu.plus.next.ui.screens.console.ConsoleScreen
import com.limbo.emu.plus.next.ui.screens.downloads.DownloadsScreen
import com.limbo.emu.plus.next.ui.screens.home.HomeScreen
import com.limbo.emu.plus.next.ui.screens.settings.SettingsScreen
import com.limbo.emu.plus.next.ui.screens.storage.StorageScreen
import com.limbo.emu.plus.next.ui.screens.wizard.WizardScreen
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun LimboNextRoot(
    container: AppContainer,
    preferences: AppPreferences,
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val machines by container.repository.machines.collectAsStateWithLifecycle(initialValue = emptyList())
    val disks by container.repository.disks.collectAsStateWithLifecycle(initialValue = emptyList())
    val snapshots by container.repository.snapshots.collectAsStateWithLifecycle(initialValue = emptyList())
    val telemetry by container.qemuEngine.telemetry.collectAsStateWithLifecycle()
    val consoleLogs by container.qemuEngine.consoleLogs.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopDestination.entries.any { it.route == currentRoute }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopDestination.entries.forEach { dest ->
                        val selected = backStackEntry?.destination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentRoute == TopDestination.MACHINES.route) {
                FloatingActionButton(
                    onClick = { navController.navigate(Routes.wizard()) },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create VM")
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopDestination.MACHINES.route,
            modifier = if (showBottomBar) Modifier.padding(innerPadding) else Modifier,
        ) {
            composable(TopDestination.MACHINES.route) {
                HomeScreen(
                    machines = machines,
                    activeMachineId = if (telemetry.activeArch != null) machines.firstOrNull { it.arch == telemetry.activeArch }?.id else null,
                    activeStatus = telemetry.status,
                    onCreateVm = { navController.navigate(Routes.wizard()) },
                    onEditVm = { id -> navController.navigate(Routes.wizard(machineId = id)) },
                    onLaunchVm = { id -> navController.navigate(Routes.console(id)) },
                    onCloneVm = { vm ->
                        scope.launch {
                            container.repository.cloneMachine(vm)
                            snackbarHostState.showSnackbar("Cloned \"${vm.name}\"")
                        }
                    },
                    onDeleteVm = { id ->
                        scope.launch {
                            container.repository.deleteMachine(id)
                            snackbarHostState.showSnackbar("VM deleted")
                        }
                    },
                    onExportJson = { vm -> container.repository.exportMachineJson(vm) },
                    onImportJson = { raw ->
                        scope.launch {
                            container.repository.importMachineJson(raw)
                                .onSuccess { snackbarHostState.showSnackbar("Imported \"${it.name}\"") }
                                .onFailure { snackbarHostState.showSnackbar("Invalid JSON: ${it.message}") }
                        }
                    },
                )
            }

            composable(TopDestination.STORAGE.route) {
                StorageScreen(
                    disks = disks,
                    snapshots = snapshots,
                    machines = machines,
                    onAddDisk = { disk ->
                        scope.launch {
                            container.repository.saveDisk(disk)
                            snackbarHostState.showSnackbar("Added disk \"${disk.name}\"")
                        }
                    },
                    onDeleteDisk = { id ->
                        scope.launch { container.repository.deleteDisk(id) }
                    },
                    onDeleteSnapshot = { id ->
                        scope.launch { container.repository.deleteSnapshot(id) }
                    },
                    onLaunchWithSnapshot = { machineId ->
                        navController.navigate(Routes.console(machineId))
                    },
                )
            }

            composable(TopDestination.DOWNLOADS.route) {
                DownloadsScreen(
                    updateChecker = container.updateChecker,
                    onCreateFromPreset = { presetId ->
                        navController.navigate(Routes.wizard(presetId = presetId))
                    },
                )
            }

            composable(TopDestination.SETTINGS.route) {
                SettingsScreen(
                    preferences = preferences,
                    settingsRepository = container.settingsRepository,
                    nativeBridgeSummary = container.nativeBridgeSummary,
                )
            }

            composable(
                route = Routes.WIZARD_PATTERN,
                arguments = listOf(
                    navArgument(Routes.WIZARD_ARG_MACHINE_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument(Routes.WIZARD_ARG_PRESET_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val machineId = entry.arguments?.getString(Routes.WIZARD_ARG_MACHINE_ID)
                val presetId = entry.arguments?.getString(Routes.WIZARD_ARG_PRESET_ID)
                val existing = machines.find { it.id == machineId }
                WizardScreen(
                    existingMachine = existing,
                    initialPresetId = presetId,
                    defaultBackend = preferences.defaultDisplayBackend,
                    onSave = { config ->
                        scope.launch {
                            container.repository.saveMachine(config)
                            snackbarHostState.showSnackbar("Saved \"${config.name}\"")
                            navController.popBackStack()
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Routes.CONSOLE,
                arguments = listOf(
                    navArgument(Routes.CONSOLE_ARG_MACHINE_ID) {
                        type = NavType.StringType
                    },
                ),
            ) { entry ->
                val machineId = entry.arguments?.getString(Routes.CONSOLE_ARG_MACHINE_ID)
                val machine = machines.find { it.id == machineId }
                if (machine != null) {
                    ConsoleScreen(
                        machine = machine,
                        engine = container.qemuEngine,
                        telemetry = telemetry,
                        consoleLogs = consoleLogs,
                        overlayOpacityDefault = preferences.overlayOpacity,
                        onCreateSnapshot = { vmId, name ->
                            scope.launch {
                                container.repository.saveSnapshot(
                                    SnapshotInfo(
                                        id = UUID.randomUUID().toString(),
                                        machineId = vmId,
                                        name = name,
                                        sizeMb = 12,
                                        createdAtEpochMs = System.currentTimeMillis(),
                                    ),
                                )
                                snackbarHostState.showSnackbar("Snapshot \"$name\" saved")
                            }
                        },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
