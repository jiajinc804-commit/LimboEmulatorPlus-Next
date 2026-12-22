package com.limbo.emu.plus.next.di

import android.content.Context
import com.limbo.emu.plus.next.core.data.local.LimboDatabase
import com.limbo.emu.plus.next.core.data.repository.LimboRepository
import com.limbo.emu.plus.next.core.data.repository.UpdateCheckerService
import com.limbo.emu.plus.next.core.data.settings.AppSettingsRepository
import com.limbo.emu.plus.next.core.qemu.QemuEngine
import com.limbo.emu.plus.next.core.qemu.SimulatedQemuEngine

/**
 * Lightweight dependency container shared across the app lifecycle.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: LimboDatabase by lazy {
        LimboDatabase.create(appContext)
    }

    val repository: LimboRepository by lazy {
        LimboRepository(database)
    }

    val settingsRepository: AppSettingsRepository by lazy {
        AppSettingsRepository(appContext)
    }

    val qemuEngine: QemuEngine by lazy {
        SimulatedQemuEngine()
    }

    val updateChecker: UpdateCheckerService by lazy {
        UpdateCheckerService()
    }
}
