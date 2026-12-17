package com.devson.netmeter.core.data.repository

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import com.devson.netmeter.core.data.nativeindex.AppIndexerNative
import com.devson.netmeter.core.domain.model.AppDetailInfo
import com.devson.netmeter.core.domain.model.AppPermission
import com.devson.netmeter.core.domain.model.AppStorageResult
import com.devson.netmeter.core.domain.model.InstalledApp
import com.devson.netmeter.core.domain.model.PermissionType
import com.devson.netmeter.core.domain.repository.AppIndexProgress
import com.devson.netmeter.core.domain.repository.AppInfoRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File

class AndroidAppInfoRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AppInfoRepository {

    companion object {
        @Volatile
        private var instance: AndroidAppInfoRepository? = null

        fun getInstance(context: Context): AndroidAppInfoRepository {
            return instance ?: synchronized(this) {
                instance ?: AndroidAppInfoRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }

    private val appContext = context.applicationContext
    private val _cachedApps = MutableStateFlow<List<InstalledApp>>(emptyList())

    @Volatile
    private var hasLoadedOnce = false

    private val snapshotFile: File by lazy {
        File(appContext.filesDir, "app_index.bin")
    }

    override fun loadInstalledAppsWithProgress(): Flow<AppIndexProgress> = flow {
        if (hasLoadedOnce && _cachedApps.value.isNotEmpty()) {
            emit(AppIndexProgress.Completed(_cachedApps.value))
            return@flow
        }

        try {
            if (AppIndexerNative.loadSnapshot(snapshotFile.absolutePath)) {
                val cached = AppIndexerNative.getAllApps()
                if (cached.isNotEmpty()) {
                    _cachedApps.value = cached
                    hasLoadedOnce = true
                    emit(AppIndexProgress.Completed(cached))
                    return@flow
                }
            }

            val pm = appContext.packageManager
            val packageInfos = queryInstalledPackages(pm)
            val total = packageInfos.size
            val result = ArrayList<InstalledApp>(total)
            var lastEmitTime = System.currentTimeMillis()

            emit(AppIndexProgress.Scanning(0, total, "Scanning 0 / $total apps..."))

            for ((index, pkgInfo) in packageInfos.withIndex()) {
                val app = mapPackageInfoToInstalledApp(pm, pkgInfo)
                if (app != null) {
                    result.add(app)
                }
                val scanned = index + 1
                val now = System.currentTimeMillis()
                if (scanned == total || scanned % 8 == 0 || (now - lastEmitTime) >= 30L) {
                    lastEmitTime = now
                    emit(AppIndexProgress.Scanning(scanned, total, "Scanning $scanned / $total apps..."))
                }
            }

            val sorted = result.sortedBy { it.appName.lowercase() }
            AppIndexerNative.upsertApps(sorted)
            AppIndexerNative.saveSnapshot(snapshotFile.absolutePath)
            _cachedApps.value = sorted
            hasLoadedOnce = true
            emit(AppIndexProgress.Completed(sorted))
        } catch (e: Exception) {
            emit(AppIndexProgress.Error(e.message ?: "Failed to query installed applications."))
        }
    }.flowOn(ioDispatcher)

    override fun refreshInstalledAppsWithProgress(): Flow<AppIndexProgress> = flow {
        try {
            if (!hasLoadedOnce) {
                AppIndexerNative.loadSnapshot(snapshotFile.absolutePath)
            }

            val pm = appContext.packageManager
            val packageInfos = queryInstalledPackages(pm)
            val pkgNames = Array(packageInfos.size) { packageInfos[it].packageName ?: "" }
            val versionCodes = LongArray(packageInfos.size) { idx ->
                val pkgInfo = packageInfos[idx]
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode.toLong()
                }
            }
            val updateTimes = LongArray(packageInfos.size) { idx -> packageInfos[idx].lastUpdateTime }

            val delta = AppIndexerNative.computeDelta(pkgNames, versionCodes, updateTimes)
            val deltaPackages = delta.addedOrUpdatedPackages

            if (deltaPackages.isEmpty()) {
                if (delta.removedCount > 0) {
                    AppIndexerNative.saveSnapshot(snapshotFile.absolutePath)
                    val updated = AppIndexerNative.getAllApps()
                    _cachedApps.value = updated
                    hasLoadedOnce = true
                    emit(AppIndexProgress.Completed(updated))
                } else {
                    if (_cachedApps.value.isEmpty() && AppIndexerNative.isAvailable()) {
                        _cachedApps.value = AppIndexerNative.getAllApps()
                    }
                    hasLoadedOnce = true
                    emit(AppIndexProgress.Completed(_cachedApps.value))
                }
                return@flow
            }

            val deltaSet = deltaPackages.toHashSet()
            val toScan = packageInfos.filter { it.packageName in deltaSet }
            val totalDelta = toScan.size
            val scannedApps = ArrayList<InstalledApp>(totalDelta)
            var lastEmitTime = System.currentTimeMillis()

            emit(AppIndexProgress.Scanning(0, totalDelta, "Checking $totalDelta new/updated apps..."))

            for ((index, pkgInfo) in toScan.withIndex()) {
                val app = mapPackageInfoToInstalledApp(pm, pkgInfo)
                if (app != null) {
                    scannedApps.add(app)
                }
                val scanned = index + 1
                val now = System.currentTimeMillis()
                if (scanned == totalDelta || scanned % 5 == 0 || (now - lastEmitTime) >= 30L) {
                    lastEmitTime = now
                    emit(
                        AppIndexProgress.Scanning(
                            scannedCount = scanned,
                            totalCount = totalDelta,
                            statusText = "Scanning $scanned / $totalDelta new/updated apps..."
                        )
                    )
                }
            }

            if (AppIndexerNative.isAvailable()) {
                AppIndexerNative.upsertApps(scannedApps)
                AppIndexerNative.saveSnapshot(snapshotFile.absolutePath)
                val fullList = AppIndexerNative.getAllApps()
                _cachedApps.value = fullList
                hasLoadedOnce = true
                emit(AppIndexProgress.Completed(fullList))
            } else {
                val merged = (_cachedApps.value.filter { it.packageName !in deltaSet } + scannedApps)
                    .sortedBy { it.appName.lowercase() }
                _cachedApps.value = merged
                hasLoadedOnce = true
                emit(AppIndexProgress.Completed(merged))
            }
        } catch (e: Exception) {
            emit(AppIndexProgress.Error(e.message ?: "Failed to refresh installed applications."))
        }
    }.flowOn(ioDispatcher)

    private fun queryInstalledPackages(pm: PackageManager): List<PackageInfo> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        } catch (_: Exception) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolveInfos.mapNotNull { it.activityInfo?.packageName }
                .distinct()
                .mapNotNull { pkg ->
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                        } else {
                            @Suppress("DEPRECATION")
                            pm.getPackageInfo(pkg, 0)
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
        }
    }

    private fun mapPackageInfoToInstalledApp(pm: PackageManager, pkgInfo: PackageInfo): InstalledApp? {
        val packageName = pkgInfo.packageName ?: return null
        val appInfo = pkgInfo.applicationInfo
        val appName = try {
            appInfo?.loadLabel(pm)?.toString() ?: packageName
        } catch (_: Exception) {
            packageName
        }
        val isSystem = appInfo?.let { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 } ?: false
        val isLaunchable = try {
            pm.getLaunchIntentForPackage(packageName) != null
        } catch (_: Exception) {
            false
        }
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        val versionName = pkgInfo.versionName
        val targetSdk = appInfo?.targetSdkVersion
        val minSdk = appInfo?.minSdkVersion
        val firstInstall = pkgInfo.firstInstallTime
        val lastUpdate = pkgInfo.lastUpdateTime
        val sourceDir = appInfo?.sourceDir
        val apkSize = if (!sourceDir.isNullOrBlank()) {
            try {
                File(sourceDir).length()
            } catch (_: Exception) {
                0L
            }
        } else {
            0L
        }

        return InstalledApp(
            packageName = packageName,
            appName = appName,
            isSystemApp = isSystem,
            versionName = versionName,
            versionCode = versionCode,
            isLaunchable = isLaunchable,
            targetSdkVersion = targetSdk,
            minSdkVersion = minSdk,
            firstInstallTime = firstInstall,
            lastUpdateTime = lastUpdate,
            sourceDir = sourceDir,
            apkSizeBytes = apkSize
        )
    }

    override suspend fun getInstalledApps(): Result<List<InstalledApp>> = withContext(ioDispatcher) {
        if (hasLoadedOnce && _cachedApps.value.isNotEmpty()) {
            return@withContext Result.success(_cachedApps.value)
        }
        try {
            val pm = appContext.packageManager
            val packageInfos = queryInstalledPackages(pm)
            val apps = packageInfos.mapNotNull { mapPackageInfoToInstalledApp(pm, it) }
                .sortedBy { it.appName.lowercase() }
            _cachedApps.value = apps
            hasLoadedOnce = true
            Result.success(apps)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getAppDetails(packageName: String): Result<AppDetailInfo> = withContext(ioDispatcher) {
        try {
            val pm = appContext.packageManager
            val pkgInfo = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
                }
            } catch (e: PackageManager.NameNotFoundException) {
                return@withContext Result.failure(e)
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }

            val appInfo = pkgInfo.applicationInfo
            val appName = try {
                appInfo?.loadLabel(pm)?.toString() ?: packageName
            } catch (_: Exception) {
                packageName
            }
            val isSystem = appInfo?.let { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 } ?: false
            val isLaunchable = try {
                pm.getLaunchIntentForPackage(packageName) != null
            } catch (_: Exception) {
                false
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
            val versionName = pkgInfo.versionName
            val targetSdk = appInfo?.targetSdkVersion
            val minSdk = appInfo?.minSdkVersion
            val firstInstall = pkgInfo.firstInstallTime
            val lastUpdate = pkgInfo.lastUpdateTime

            // Installer Source
            val installerPackageName: String? = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val installSourceInfo = pm.getInstallSourceInfo(packageName)
                    installSourceInfo.installingPackageName ?: installSourceInfo.initiatingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstallerPackageName(packageName)
                }
            } catch (_: Exception) {
                null
            }

            // Permissions
            val requestedPerms = pkgInfo.requestedPermissions ?: emptyArray()
            val requestedFlags = pkgInfo.requestedPermissionsFlags ?: intArrayOf()
            val permissions = requestedPerms.mapIndexed { index, permName ->
                val isGranted = if (index < requestedFlags.size) {
                    (requestedFlags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                } else {
                    false
                }
                val permInfo = try {
                    pm.getPermissionInfo(permName, 0)
                } catch (_: Exception) {
                    null
                }
                val label = permInfo?.loadLabel(pm)?.toString()
                val description = permInfo?.loadDescription(pm)?.toString()
                @Suppress("DEPRECATION")
                val type = if (permInfo == null) {
                    PermissionType.UNKNOWN
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    when (permInfo.protection) {
                        PermissionInfo.PROTECTION_DANGEROUS -> PermissionType.RUNTIME
                        PermissionInfo.PROTECTION_SIGNATURE -> PermissionType.SIGNATURE
                        PermissionInfo.PROTECTION_NORMAL -> PermissionType.NORMAL
                        else -> {
                            if ((permInfo.protectionFlags and PermissionInfo.PROTECTION_FLAG_SYSTEM) != 0 ||
                                (permInfo.protectionFlags and PermissionInfo.PROTECTION_FLAG_DEVELOPMENT) != 0) {
                                PermissionType.SPECIAL
                            } else {
                                PermissionType.UNKNOWN
                            }
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    when (permInfo.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE) {
                        PermissionInfo.PROTECTION_DANGEROUS -> PermissionType.RUNTIME
                        PermissionInfo.PROTECTION_SIGNATURE -> PermissionType.SIGNATURE
                        PermissionInfo.PROTECTION_NORMAL -> PermissionType.NORMAL
                        else -> {
                            if ((permInfo.protectionLevel and PermissionInfo.PROTECTION_FLAG_SYSTEM) != 0 ||
                                (permInfo.protectionLevel and PermissionInfo.PROTECTION_FLAG_DEVELOPMENT) != 0) {
                                PermissionType.SPECIAL
                            } else {
                                PermissionType.UNKNOWN
                            }
                        }
                    }
                }
                val isMajor = isMajorPermission(permName)
                AppPermission(
                    name = permName,
                    label = label,
                    description = description,
                    isGranted = isGranted,
                    type = type,
                    isMajor = isMajor
                )
            }.sortedWith(
                compareByDescending<AppPermission> { it.isMajor }
                    .thenByDescending { it.type == PermissionType.RUNTIME }
                    .thenByDescending { it.isGranted }
                    .thenBy { it.name }
            )

            // Storage Stats
            val storageResult: AppStorageResult = try {
                val storageStatsManager = appContext.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                if (storageStatsManager == null || appInfo == null) {
                    AppStorageResult.Unavailable("Storage statistics service is unavailable")
                } else {
                    val uuid = appInfo.storageUuid ?: StorageManager.UUID_DEFAULT
                    val stats = storageStatsManager.queryStatsForPackage(uuid, packageName, Process.myUserHandle())
                    AppStorageResult.Success(
                        appBytes = stats.appBytes,
                        dataBytes = stats.dataBytes,
                        cacheBytes = stats.cacheBytes,
                        totalBytes = stats.appBytes + stats.dataBytes + stats.cacheBytes
                    )
                }
            } catch (_: SecurityException) {
                AppStorageResult.PermissionRequired
            } catch (e: Exception) {
                AppStorageResult.Unavailable(e.message ?: "Failed to retrieve storage statistics")
            }

            val sourceDir = appInfo?.sourceDir
            val apkSizeBytes = if (!sourceDir.isNullOrBlank()) {
                try {
                    File(sourceDir).length()
                } catch (_: Exception) {
                    0L
                }
            } else {
                0L
            }

            Result.success(
                AppDetailInfo(
                    packageName = packageName,
                    appName = appName,
                    versionName = versionName,
                    versionCode = versionCode,
                    minSdkVersion = minSdk,
                    targetSdkVersion = targetSdk,
                    isSystemApp = isSystem,
                    isLaunchable = isLaunchable,
                    firstInstallTime = firstInstall,
                    lastUpdateTime = lastUpdate,
                    installerPackageName = installerPackageName,
                    permissions = permissions,
                    storageResult = storageResult,
                    sourceDir = sourceDir,
                    apkSizeBytes = apkSizeBytes
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isMajorPermission(permName: String): Boolean {
        val upper = permName.uppercase()
        return upper.contains("CAMERA") ||
            upper.contains("STORAGE") ||
            upper.contains("MEDIA") ||
            upper.contains("VIBRAT") ||
            upper.contains("LOCATION") ||
            upper.contains("RECORD_AUDIO") ||
            upper.contains("MICROPHONE") ||
            upper.contains("PHONE") ||
            upper.contains("CALL") ||
            upper.contains("SMS") ||
            upper.contains("CONTACT") ||
            upper.contains("CALENDAR") ||
            upper.contains("NOTIFICATION") ||
            upper.contains("BLUETOOTH") ||
            upper.contains("SENSOR") ||
            upper.contains("ACTIVITY_RECOGNITION") ||
            upper.contains("BIOMETRIC") ||
            upper.contains("FINGERPRINT") ||
            upper.contains("SYSTEM_ALERT_WINDOW") ||
            upper.contains("INSTALL_PACKAGES") ||
            upper.contains("USAGE_STATS")
    }
}
