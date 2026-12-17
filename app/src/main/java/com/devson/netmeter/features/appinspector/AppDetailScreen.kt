package com.devson.netmeter.features.appinspector

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.devson.netmeter.core.domain.model.AppDetailInfo
import com.devson.netmeter.core.domain.model.AppPermission
import com.devson.netmeter.core.domain.model.AppStorageResult
import com.devson.netmeter.core.domain.model.PermissionType
import com.devson.netmeter.core.permission.UsagePermissionHelper
import com.devson.netmeter.core.ui.InfoModalButton
import com.devson.netmeter.core.util.FormatUtils
import com.devson.netmeter.features.apkanalyzer.domain.model.ApkAnalysisResult
import com.devson.netmeter.features.apkanalyzer.ui.components.ApkComponentsTab
import com.devson.netmeter.features.apkanalyzer.ui.components.ApkFilesTab
import com.devson.netmeter.features.apkanalyzer.ui.components.ApkManifestTab
import com.devson.netmeter.features.apkanalyzer.ui.components.ApkOverviewTab
import com.devson.netmeter.features.apkanalyzer.ui.components.ApkPermissionsTab
import com.devson.netmeter.features.apkanalyzer.ui.components.ApkSecurityTab
import com.devson.netmeter.features.apkanalyzer.ui.components.ApkSignatureTab
import androidx.compose.ui.unit.sp

enum class PermissionFilter(val label: String) {
    ALL("All"),
    MAJOR("Major"),
    GRANTED("Granted"),
    DENIED("Denied"),
    RUNTIME("Runtime / Dangerous")
}

@Composable
fun AppDetailScreen(
    packageName: String,
    modifier: Modifier = Modifier,
    viewModel: AppInspectorViewModel = viewModel(),
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(packageName) {
        viewModel.loadAppDetails(packageName)
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearUserMessage()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (val detailState = uiState.detailState) {
            is AppDetailContentState.Loading, AppDetailContentState.Idle -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Loading application details...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is AppDetailContentState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Unable to Inspect Application",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = detailState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = onNavigateBack) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Back")
                                }
                                Button(onClick = { viewModel.loadAppDetails(packageName, isRefresh = true) }) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }

            is AppDetailContentState.Success -> {
                AppDetailContent(
                    detail = detailState.detail,
                    uiState = uiState,
                    viewModel = viewModel,
                    onRefresh = { viewModel.loadAppDetails(packageName, isRefresh = true) },
                    onCopyPackage = { viewModel.copyPackageName(context, detailState.detail.packageName) },
                    onLaunchApp = { viewModel.launchApp(context, detailState.detail.packageName) },
                    onOpenAppInfo = { viewModel.openAppInfo(context, detailState.detail.packageName) },
                    onOpenPermissions = { viewModel.openPermissions(context, detailState.detail.packageName) },
                    onOpenStorage = { viewModel.openStorageSettings(context, detailState.detail.packageName) },
                    onGrantUsageAccess = { UsagePermissionHelper.openUsageAccessSettings(context) }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun AppDetailContent(
    detail: AppDetailInfo,
    uiState: AppInspectorUiState,
    viewModel: AppInspectorViewModel,
    onRefresh: () -> Unit,
    onCopyPackage: () -> Unit,
    onLaunchApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenStorage: () -> Unit,
    onGrantUsageAccess: () -> Unit
) {
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportApkReport(uri)
        }
    }

    val apkResult = uiState.apkAnalysisResult

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact App Header Surface
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InspectorAppIcon(
                        packageName = detail.packageName,
                        modifier = Modifier.size(52.dp)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = detail.appName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = detail.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            IconButton(
                                onClick = onCopyPackage,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy package name",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        val sizeText = if (detail.apkSizeBytes > 0L) {
                            " • ${FormatUtils.formatBytes(detail.apkSizeBytes)}"
                        } else ""
                        Text(
                            text = "v${detail.versionName ?: "1.0"} (${detail.versionCode})$sizeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (apkResult != null) {
                        IconButton(
                            onClick = { exportLauncher.launch("${detail.packageName}_report.json") },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = "Export JSON Report",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text(if (detail.isSystemApp) "System App" else "User App") }
                    )
                    SuggestionChip(
                        onClick = {},
                        label = { Text(if (detail.isLaunchable) "Launchable" else "No Launcher") }
                    )
                    if (uiState.isAnalyzingApk) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Analyzing APK...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Scrollable Tabs for NetMeter Overview + Full APK Analyzer Sections
        SecondaryScrollableTabRow(
            selectedTabIndex = uiState.selectedDetailTab.ordinal,
            modifier = Modifier.fillMaxWidth(),
            edgePadding = 12.dp,
            divider = {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            }
        ) {
            AppDetailTab.entries.forEach { tab ->
                val countBadge = if (apkResult != null) {
                    when (tab) {
                        AppDetailTab.PERMISSIONS -> "(${apkResult.permissionSummary.totalCount})"
                        AppDetailTab.COMPONENTS -> "(${apkResult.components.size})"
                        AppDetailTab.SECURITY -> "(${apkResult.security.findings.size})"
                        AppDetailTab.FILES -> "(${apkResult.archive.dexFiles.size} DEX)"
                        else -> ""
                    }
                } else if (tab == AppDetailTab.PERMISSIONS) {
                    "(${detail.permissions.size})"
                } else ""

                Tab(
                    selected = uiState.selectedDetailTab == tab,
                    onClick = { viewModel.selectDetailTab(tab) },
                    text = {
                        Text(
                            text = "${tab.title} $countBadge".trim(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (uiState.selectedDetailTab == tab) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        )
                    }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            when (uiState.selectedDetailTab) {
                AppDetailTab.OVERVIEW -> {
                    AppOverviewAndUsageTab(
                        detail = detail,
                        apkResult = apkResult,
                        onLaunchApp = onLaunchApp,
                        onOpenAppInfo = onOpenAppInfo,
                        onOpenPermissions = onOpenPermissions,
                        onOpenStorage = onOpenStorage,
                        onGrantUsageAccess = onGrantUsageAccess
                    )
                }
                AppDetailTab.PERMISSIONS -> {
                    AppPermissionsUnifiedTab(
                        detail = detail,
                        apkResult = apkResult,
                        isAnalyzingApk = uiState.isAnalyzingApk,
                        apkAnalysisError = uiState.apkAnalysisError,
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }
                AppDetailTab.COMPONENTS -> {
                    ApkAnalysisTabContainer(
                        apkResult = apkResult,
                        isAnalyzing = uiState.isAnalyzingApk,
                        error = uiState.apkAnalysisError
                    ) { result ->
                        ApkComponentsTab(
                            components = result.components,
                            summary = result.componentsSummary,
                            searchQuery = uiState.apkCompSearchQuery,
                            onSearchQueryChange = { viewModel.setApkCompSearchQuery(it) },
                            selectedType = uiState.apkCompType,
                            onTypeSelected = { viewModel.setApkCompType(it) },
                            onlyExported = uiState.apkCompExportedOnly,
                            onToggleExportedOnly = { viewModel.toggleApkCompExportedOnly() }
                        )
                    }
                }
                AppDetailTab.SIGNATURE -> {
                    ApkAnalysisTabContainer(
                        apkResult = apkResult,
                        isAnalyzing = uiState.isAnalyzingApk,
                        error = uiState.apkAnalysisError
                    ) { result ->
                        ApkSignatureTab(signatureInfo = result.signature)
                    }
                }
                AppDetailTab.SECURITY -> {
                    ApkAnalysisTabContainer(
                        apkResult = apkResult,
                        isAnalyzing = uiState.isAnalyzingApk,
                        error = uiState.apkAnalysisError
                    ) { result ->
                        ApkSecurityTab(
                            securityReport = result.security,
                            selectedSeverity = uiState.apkSecuritySeverity,
                            onSeveritySelected = { viewModel.setApkSecuritySeverity(it) }
                        )
                    }
                }
                AppDetailTab.FILES -> {
                    ApkAnalysisTabContainer(
                        apkResult = apkResult,
                        isAnalyzing = uiState.isAnalyzingApk,
                        error = uiState.apkAnalysisError
                    ) { result ->
                        ApkFilesTab(archiveInfo = result.archive)
                    }
                }
                AppDetailTab.MANIFEST -> {
                    ApkAnalysisTabContainer(
                        apkResult = apkResult,
                        isAnalyzing = uiState.isAnalyzingApk,
                        error = uiState.apkAnalysisError
                    ) { result ->
                        ApkManifestTab(manifestData = result.manifest)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkAnalysisTabContainer(
    apkResult: ApkAnalysisResult?,
    isAnalyzing: Boolean,
    error: String?,
    content: @Composable (ApkAnalysisResult) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        when {
            apkResult != null -> content(apkResult)
            isAnalyzing -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Running offline APK static analysis...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = error ?: "APK static analysis unavailable for this package.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPermissionsUnifiedTab(
    detail: AppDetailInfo,
    apkResult: ApkAnalysisResult?,
    isAnalyzingApk: Boolean,
    apkAnalysisError: String?,
    uiState: AppInspectorUiState,
    viewModel: AppInspectorViewModel
) {
    var showApkCategorized by remember { mutableStateOf(false) }
    var selectedPermFilter by remember { mutableStateOf(PermissionFilter.ALL) }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            SegmentedButton(
                selected = !showApkCategorized,
                onClick = { showApkCategorized = false },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text("Runtime Status (${detail.permissions.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SegmentedButton(
                selected = showApkCategorized,
                onClick = { showApkCategorized = true },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                val apkCount = apkResult?.permissionSummary?.totalCount
                Text(
                    text = if (apkCount != null) "APK Categorized ($apkCount)" else "APK Categorized",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showApkCategorized) {
            ApkAnalysisTabContainer(
                apkResult = apkResult,
                isAnalyzing = isAnalyzingApk,
                error = apkAnalysisError
            ) { result ->
                ApkPermissionsTab(
                    permissions = result.permissions,
                    summary = result.permissionSummary,
                    searchQuery = uiState.apkPermSearchQuery,
                    onSearchQueryChange = { viewModel.setApkPermSearchQuery(it) },
                    selectedCategory = uiState.apkPermCategory,
                    onCategorySelected = { viewModel.setApkPermCategory(it) },
                    onlyDangerous = uiState.apkPermDangerousOnly,
                    onToggleDangerousOnly = { viewModel.toggleApkPermDangerousOnly() }
                )
            }
        } else {
            val totalPerms = detail.permissions.size
            val majorCount = detail.permissions.count { it.isMajor }
            val grantedCount = detail.permissions.count { it.isGranted }
            val runtimeCount = detail.permissions.count { it.type == PermissionType.RUNTIME }

            val filteredPerms = detail.permissions.filter { perm ->
                when (selectedPermFilter) {
                    PermissionFilter.ALL -> true
                    PermissionFilter.MAJOR -> perm.isMajor
                    PermissionFilter.GRANTED -> perm.isGranted
                    PermissionFilter.DENIED -> !perm.isGranted
                    PermissionFilter.RUNTIME -> perm.type == PermissionType.RUNTIME
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$majorCount major • $grantedCount granted • ${totalPerms - grantedCount} denied • $runtimeCount runtime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            InfoModalButton(
                                title = "Declared Permissions",
                                message = "Reports permissions declared in the manifest via PackageManager along with their live grant state on this device. Major device capabilities (Camera, Storage, Location, Microphone, etc.) are highlighted at the top."
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PermissionFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedPermFilter == filter,
                                    onClick = { selectedPermFilter = filter },
                                    label = { Text(filter.label) }
                                )
                            }
                        }
                    }
                }

                if (filteredPerms.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No permissions match the selected filter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredPerms, key = { it.name }) { perm ->
                        PermissionItemCard(permission = perm)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppOverviewAndUsageTab(
    detail: AppDetailInfo,
    apkResult: ApkAnalysisResult?,
    onLaunchApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenStorage: () -> Unit,
    onGrantUsageAccess: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        // Action Buttons Row
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Android Management Actions",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Primary Action: Open App (if launchable)
                    if (detail.isLaunchable) {
                        Button(
                            onClick = onLaunchApp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open Application",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Settings Actions: Adaptive layout based on screen width
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWide = maxWidth >= 400.dp
                        if (isWide) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onOpenAppInfo,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "App Info",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onOpenPermissions,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Security,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Permissions",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = onOpenStorage,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storage,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Manage Storage & Cache",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            // Compact phone portrait: full width stacked buttons so text is NEVER cramped
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onOpenAppInfo,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "App Info in Settings",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = onOpenPermissions,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Security,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Permission Settings",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = onOpenStorage,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storage,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Manage Storage & Cache",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // App Metadata Overview Card
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Package Metadata",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    MetadataRow("Version Name", detail.versionName ?: "Not specified")
                    MetadataRow("Version Code", detail.versionCode.toString())
                    MetadataRow("Target SDK", detail.targetSdkVersion?.let { "API $it" } ?: "Unavailable")
                    MetadataRow("Minimum SDK", detail.minSdkVersion?.let { "API $it" } ?: "Unavailable")
                    apkResult?.metadata?.compileSdkVersion?.let { compileSdk ->
                        MetadataRow("Compile SDK", "API $compileSdk")
                    }
                    MetadataRow("First Installed", FormatUtils.formatDateTime(detail.firstInstallTime))
                    MetadataRow("Last Updated", FormatUtils.formatDateTime(detail.lastUpdateTime))
                    MetadataRow("Installer / Source", detail.installerPackageName ?: "Direct Install / System")
                    if (!detail.sourceDir.isNullOrBlank()) {
                        MetadataRow("APK Path", detail.sourceDir)
                    }
                    if (detail.apkSizeBytes > 0L) {
                        MetadataRow("APK Size", FormatUtils.formatBytes(detail.apkSizeBytes))
                    }
                    if (apkResult != null) {
                        MetadataRow("DEX Files", "${apkResult.archive.dexFiles.size}")
                        if (apkResult.metadata.supportedAbis.isNotEmpty()) {
                            MetadataRow("Supported ABIs", apkResult.metadata.supportedAbis.joinToString(", "))
                        }
                        MetadataRow("Security Findings", "${apkResult.security.findings.size} (${apkResult.security.highRiskCount} high-risk)")
                    }
                }
            }
        }

        // Storage Statistics Card
        item {
            StorageStatsSection(
                storageResult = detail.storageResult,
                onOpenStorage = onOpenStorage,
                onGrantUsageAccess = onGrantUsageAccess
            )
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun StorageStatsSection(
    storageResult: AppStorageResult,
    onOpenStorage: () -> Unit,
    onGrantUsageAccess: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Storage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Storage Information",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            when (storageResult) {
                is AppStorageResult.Success -> {
                    Text(
                        text = "Total Storage: ${FormatUtils.formatBytes(storageResult.totalBytes)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    MetadataRow("Application Code (APK)", FormatUtils.formatBytes(storageResult.appBytes))
                    MetadataRow("User Data", FormatUtils.formatBytes(storageResult.dataBytes))
                    MetadataRow("Cache", FormatUtils.formatBytes(storageResult.cacheBytes))

                    Spacer(modifier = Modifier.height(4.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Cache Management Notice",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Android security prohibits third-party applications from clearing other applications' cache directly. You can manually tap Clear cache in system settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenStorage,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Storage Settings to Clear Cache")
                            }
                        }
                    }
                }

                is AppStorageResult.PermissionRequired -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Usage Access Required for Storage Statistics",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Android requires Usage Access permission to read package storage statistics. Storage values are not fabricated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = onGrantUsageAccess,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Grant Usage Access")
                            }
                        }
                    }
                }

                is AppStorageResult.Unavailable -> {
                    Text(
                        text = "Storage statistics unavailable: ${storageResult.reason}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionItemCard(permission: AppPermission) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (permission.isMajor) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (permission.isMajor) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        } else null
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (permission.isMajor) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Major Capability",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = permission.label ?: permission.name.substringAfterLast('.'),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (permission.isGranted) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Granted",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Granted",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Not Granted",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Denied",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = permission.name,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!permission.description.isNullOrBlank()) {
                Text(
                    text = permission.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SuggestionChip(
                    onClick = {},
                    label = {
                        Text(
                            text = permission.type.label,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )

                if (permission.isMajor) {
                    SuggestionChip(
                        onClick = {},
                        label = {
                            Text(
                                text = "Major Capability",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = null
                    )
                }
            }
        }
    }
}
