package com.devson.netmeter.features.appinspector

import com.devson.netmeter.core.domain.model.AppDetailInfo
import com.devson.netmeter.core.domain.model.InstalledApp
import com.devson.netmeter.features.apkanalyzer.domain.model.ApkAnalysisResult
import com.devson.netmeter.features.apkanalyzer.domain.model.ApkComponentType
import com.devson.netmeter.features.apkanalyzer.domain.model.ApkPermissionCategory
import com.devson.netmeter.features.apkanalyzer.domain.model.SecuritySeverity

enum class AppFilterType(val label: String) {
    ALL("All Apps"),
    USER("User Apps"),
    SYSTEM("System Apps"),
    LAUNCHABLE("Launchable")
}

enum class AppSortOrder(val label: String) {
    NAME_ASC("Name (A to Z)"),
    NAME_DESC("Name (Z to A)"),
    PACKAGE_ASC("Package (A to Z)"),
    UPDATED_DESC("Recently Updated")
}

sealed interface AppListContentState {
    data object Loading : AppListContentState
    data object Empty : AppListContentState
    data class Error(val message: String) : AppListContentState
    data class Success(
        val apps: List<InstalledApp>,
        val totalCount: Int,
        val filteredCount: Int
    ) : AppListContentState
}

sealed interface AppDetailContentState {
    data object Idle : AppDetailContentState
    data object Loading : AppDetailContentState
    data class Error(val message: String) : AppDetailContentState
    data class Success(val detail: AppDetailInfo) : AppDetailContentState
}

enum class AppDetailTab(val title: String) {
    OVERVIEW("Overview & Usage"),
    PERMISSIONS("Permissions"),
    COMPONENTS("Components"),
    SIGNATURE("Signature"),
    SECURITY("Security"),
    FILES("Files & DEX"),
    MANIFEST("Manifest")
}

data class AppInspectorUiState(
    val listState: AppListContentState = AppListContentState.Loading,
    val detailState: AppDetailContentState = AppDetailContentState.Idle,
    val searchQuery: String = "",
    val filterType: AppFilterType = AppFilterType.ALL,
    val sortOrder: AppSortOrder = AppSortOrder.NAME_ASC,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val loadingStatusText: String = "",
    val hasLoadedOnce: Boolean = false,
    val userMessage: String? = null,
    // APK Analyzer integration inside AppDetailScreen
    val selectedDetailTab: AppDetailTab = AppDetailTab.OVERVIEW,
    val apkAnalysisResult: ApkAnalysisResult? = null,
    val isAnalyzingApk: Boolean = false,
    val apkAnalysisError: String? = null,
    val apkPermSearchQuery: String = "",
    val apkPermCategory: ApkPermissionCategory? = null,
    val apkPermDangerousOnly: Boolean = false,
    val apkCompSearchQuery: String = "",
    val apkCompType: ApkComponentType? = null,
    val apkCompExportedOnly: Boolean = false,
    val apkSecuritySeverity: SecuritySeverity? = null
)
