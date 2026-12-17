package com.devson.netmeter.features.appinspector

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devson.netmeter.core.data.repository.AndroidAppInfoRepository
import com.devson.netmeter.core.domain.model.InstalledApp
import com.devson.netmeter.core.domain.repository.AppIndexProgress
import com.devson.netmeter.core.domain.repository.AppInfoRepository
import com.devson.netmeter.core.util.AppActionsHelper
import com.devson.netmeter.features.apkanalyzer.data.export.ApkReportExporter
import com.devson.netmeter.features.apkanalyzer.data.repository.ApkAnalyzerRepositoryImpl
import com.devson.netmeter.features.apkanalyzer.domain.model.ApkComponentType
import com.devson.netmeter.features.apkanalyzer.domain.model.ApkPermissionCategory
import com.devson.netmeter.features.apkanalyzer.domain.model.SecuritySeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AppInspectorViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: AppInfoRepository = AndroidAppInfoRepository.getInstance(application),
    private val apkAnalyzerRepository: ApkAnalyzerRepositoryImpl = ApkAnalyzerRepositoryImpl(application),
    private val reportExporter: ApkReportExporter = ApkReportExporter()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AppInspectorUiState())
    val uiState: StateFlow<AppInspectorUiState> = _uiState.asStateFlow()

    private var rawApps: List<InstalledApp> = emptyList()
    private var loadJob: Job? = null
    private var apkAnalysisJob: Job? = null

    init {
        loadInstalledApps()
    }

    fun loadInstalledApps(isRefresh: Boolean = false) {
        if (isRefresh) {
            refreshApps()
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    listState = AppListContentState.Loading,
                    scannedCount = 0,
                    totalCount = 0,
                    loadingStatusText = "Loading app index..."
                )
            }
            repository.loadInstalledAppsWithProgress().collect { progress ->
                handleIndexProgress(progress, isRefreshFlow = false)
            }
        }
    }

    fun refreshApps() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    scannedCount = 0,
                    totalCount = 0,
                    loadingStatusText = "Checking for app updates..."
                )
            }
            repository.refreshInstalledAppsWithProgress().collect { progress ->
                handleIndexProgress(progress, isRefreshFlow = true)
            }
        }
    }

    private fun handleIndexProgress(progress: AppIndexProgress, isRefreshFlow: Boolean) {
        when (progress) {
            is AppIndexProgress.Scanning -> {
                _uiState.update {
                    it.copy(
                        isLoading = !isRefreshFlow && !it.hasLoadedOnce,
                        isRefreshing = isRefreshFlow,
                        scannedCount = progress.scannedCount,
                        totalCount = progress.totalCount,
                        loadingStatusText = progress.statusText
                    )
                }
            }
            is AppIndexProgress.Completed -> {
                rawApps = progress.apps
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        hasLoadedOnce = true,
                        scannedCount = progress.apps.size,
                        totalCount = progress.apps.size,
                        loadingStatusText = ""
                    )
                }
                applyFiltersAndSort()
            }
            is AppIndexProgress.Error -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        loadingStatusText = "",
                        listState = if (rawApps.isEmpty()) {
                            AppListContentState.Error(progress.message)
                        } else {
                            it.listState
                        },
                        userMessage = if (rawApps.isNotEmpty()) progress.message else null
                    )
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        applyFiltersAndSort()
    }

    fun updateFilterType(filterType: AppFilterType) {
        _uiState.update { it.copy(filterType = filterType) }
        applyFiltersAndSort()
    }

    fun updateSortOrder(sortOrder: AppSortOrder) {
        _uiState.update { it.copy(sortOrder = sortOrder) }
        applyFiltersAndSort()
    }

    private fun applyFiltersAndSort() {
        val query = _uiState.value.searchQuery.trim().lowercase()
        val filter = _uiState.value.filterType
        val sort = _uiState.value.sortOrder

        val filtered = rawApps.filter { app ->
            val matchesFilter = when (filter) {
                AppFilterType.ALL -> true
                AppFilterType.USER -> !app.isSystemApp
                AppFilterType.SYSTEM -> app.isSystemApp
                AppFilterType.LAUNCHABLE -> app.isLaunchable
            }
            val matchesQuery = if (query.isEmpty()) {
                true
            } else {
                app.appName.lowercase().contains(query) || app.packageName.lowercase().contains(query)
            }
            matchesFilter && matchesQuery
        }

        val sorted = when (sort) {
            AppSortOrder.NAME_ASC -> filtered.sortedBy { it.appName.lowercase() }
            AppSortOrder.NAME_DESC -> filtered.sortedByDescending { it.appName.lowercase() }
            AppSortOrder.PACKAGE_ASC -> filtered.sortedBy { it.packageName.lowercase() }
            AppSortOrder.UPDATED_DESC -> filtered.sortedByDescending { it.lastUpdateTime }
        }

        val state = if (sorted.isEmpty()) {
            AppListContentState.Empty
        } else {
            AppListContentState.Success(
                apps = sorted,
                totalCount = rawApps.size,
                filteredCount = sorted.size
            )
        }

        _uiState.update { it.copy(listState = state) }
    }

    fun loadAppDetails(packageName: String, isRefresh: Boolean = false) {
        apkAnalysisJob?.cancel()
        viewModelScope.launch {
            if (!isRefresh) {
                _uiState.update {
                    it.copy(
                        detailState = AppDetailContentState.Loading,
                        selectedDetailTab = AppDetailTab.OVERVIEW,
                        apkAnalysisResult = null,
                        isAnalyzingApk = false,
                        apkAnalysisError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        apkAnalysisResult = null,
                        isAnalyzingApk = false,
                        apkAnalysisError = null
                    )
                }
            }

            repository.getAppDetails(packageName).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(detailState = AppDetailContentState.Success(detail)) }
                    val sourceDir = detail.sourceDir
                    if (!sourceDir.isNullOrBlank()) {
                        runApkAnalysis(sourceDir)
                    } else {
                        _uiState.update {
                            it.copy(
                                isAnalyzingApk = false,
                                apkAnalysisError = "APK path unavailable for this package."
                            )
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            detailState = AppDetailContentState.Error(
                                error.message ?: "Application metadata is unavailable for $packageName."
                            )
                        )
                    }
                }
            )
        }
    }

    private fun runApkAnalysis(sourceDir: String) {
        apkAnalysisJob?.cancel()
        apkAnalysisJob = viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzingApk = true, apkAnalysisError = null) }
            val result = apkAnalyzerRepository.analyzeApkFile(File(sourceDir))
            result.fold(
                onSuccess = { analysis ->
                    _uiState.update {
                        it.copy(
                            apkAnalysisResult = analysis,
                            isAnalyzingApk = false,
                            apkAnalysisError = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isAnalyzingApk = false,
                            apkAnalysisError = error.message ?: "Unable to analyze APK file."
                        )
                    }
                }
            )
        }
    }

    fun selectDetailTab(tab: AppDetailTab) {
        _uiState.update { it.copy(selectedDetailTab = tab) }
    }

    fun setApkPermSearchQuery(query: String) {
        _uiState.update { it.copy(apkPermSearchQuery = query) }
    }

    fun setApkPermCategory(category: ApkPermissionCategory?) {
        _uiState.update { it.copy(apkPermCategory = category) }
    }

    fun toggleApkPermDangerousOnly() {
        _uiState.update { it.copy(apkPermDangerousOnly = !it.apkPermDangerousOnly) }
    }

    fun setApkCompSearchQuery(query: String) {
        _uiState.update { it.copy(apkCompSearchQuery = query) }
    }

    fun setApkCompType(type: ApkComponentType?) {
        _uiState.update { it.copy(apkCompType = type) }
    }

    fun toggleApkCompExportedOnly() {
        _uiState.update { it.copy(apkCompExportedOnly = !it.apkCompExportedOnly) }
    }

    fun setApkSecuritySeverity(severity: SecuritySeverity?) {
        _uiState.update { it.copy(apkSecuritySeverity = severity) }
    }

    fun exportApkReport(uri: Uri) {
        val result = _uiState.value.apkAnalysisResult ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        reportExporter.exportToJson(result, out)
                    } ?: throw IllegalStateException("Could not open destination file")
                }
                _uiState.update { it.copy(userMessage = "Report exported successfully.") }
            } catch (e: Exception) {
                _uiState.update { it.copy(userMessage = "Export failed: ${e.message}") }
            }
        }
    }

    fun clearDetailState() {
        apkAnalysisJob?.cancel()
        _uiState.update {
            it.copy(
                detailState = AppDetailContentState.Idle,
                apkAnalysisResult = null,
                isAnalyzingApk = false,
                apkAnalysisError = null
            )
        }
    }

    fun copyPackageName(context: Context, packageName: String) {
        val success = AppActionsHelper.copyPackageName(context, packageName)
        if (success) {
            _uiState.update { it.copy(userMessage = "Copied package: $packageName") }
        } else {
            _uiState.update { it.copy(userMessage = "Failed to copy package name to clipboard.") }
        }
    }

    fun launchApp(context: Context, packageName: String) {
        val success = AppActionsHelper.launchApp(context, packageName)
        if (!success) {
            _uiState.update { it.copy(userMessage = "Cannot launch app: no launcher activity found.") }
        }
    }

    fun openAppInfo(context: Context, packageName: String) {
        val success = AppActionsHelper.openAppInfo(context, packageName)
        if (!success) {
            _uiState.update { it.copy(userMessage = "Could not open system settings for this app.") }
        }
    }

    fun openPermissions(context: Context, packageName: String) {
        val success = AppActionsHelper.openManagePermissions(context, packageName)
        if (!success) {
            _uiState.update { it.copy(userMessage = "Could not open permission settings.") }
        }
    }

    fun openStorageSettings(context: Context, packageName: String) {
        val success = AppActionsHelper.openStorageSettings(context, packageName)
        if (!success) {
            _uiState.update { it.copy(userMessage = "Could not open storage settings.") }
        }
    }

    fun clearUserMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }
}
