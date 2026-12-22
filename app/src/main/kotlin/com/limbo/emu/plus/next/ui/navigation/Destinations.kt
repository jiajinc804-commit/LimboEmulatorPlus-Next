package com.limbo.emu.plus.next.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.ui.graphics.vector.ImageVector
import com.limbo.emu.plus.next.R

enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    MACHINES(
        route = "machines",
        labelRes = R.string.nav_machines,
        selectedIcon = Icons.Rounded.DeveloperBoard,
        unselectedIcon = Icons.Outlined.DeveloperBoard,
    ),
    STORAGE(
        route = "storage",
        labelRes = R.string.nav_storage,
        selectedIcon = Icons.Rounded.Storage,
        unselectedIcon = Icons.Outlined.Storage,
    ),
    DOWNLOADS(
        route = "downloads",
        labelRes = R.string.nav_downloads,
        selectedIcon = Icons.Rounded.CloudDownload,
        unselectedIcon = Icons.Outlined.CloudDownload,
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

object Routes {
    const val WIZARD = "wizard"
    const val WIZARD_ARG_MACHINE_ID = "machineId"
    const val WIZARD_ARG_PRESET_ID = "presetId"
    const val WIZARD_PATTERN = "wizard?machineId={machineId}&presetId={presetId}"

    const val CONSOLE = "console/{machineId}"
    const val CONSOLE_ARG_MACHINE_ID = "machineId"

    fun wizard(machineId: String? = null, presetId: String? = null): String {
        val params = buildList {
            if (!machineId.isNullOrBlank()) add("machineId=$machineId")
            if (!presetId.isNullOrBlank()) add("presetId=$presetId")
        }
        return if (params.isEmpty()) WIZARD else "$WIZARD?${params.joinToString("&")}"
    }

    fun console(machineId: String): String = "console/$machineId"
}
