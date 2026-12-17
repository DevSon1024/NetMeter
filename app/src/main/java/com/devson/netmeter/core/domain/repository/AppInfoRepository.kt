package com.devson.netmeter.core.domain.repository

import com.devson.netmeter.core.domain.model.AppDetailInfo
import com.devson.netmeter.core.domain.model.InstalledApp
import kotlinx.coroutines.flow.Flow

sealed interface AppIndexProgress {
    data class Scanning(
        val scannedCount: Int,
        val totalCount: Int,
        val statusText: String
    ) : AppIndexProgress

    data class Completed(val apps: List<InstalledApp>) : AppIndexProgress
    data class Error(val message: String) : AppIndexProgress
}

interface AppInfoRepository {
    suspend fun getInstalledApps(): Result<List<InstalledApp>>
    fun loadInstalledAppsWithProgress(): Flow<AppIndexProgress>
    fun refreshInstalledAppsWithProgress(): Flow<AppIndexProgress>
    suspend fun getAppDetails(packageName: String): Result<AppDetailInfo>
}
