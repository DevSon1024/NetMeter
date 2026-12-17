package com.devson.netmeter.core.data.nativeindex

import com.devson.netmeter.core.domain.model.InstalledApp
import org.json.JSONArray

data class DeltaResult(
    val addedOrUpdatedPackages: List<String>,
    val removedCount: Int
)

/**
 * JNI bridge to the C++ NDK incremental app indexer (`netmeter_app_indexer`).
 * Handles binary snapshot persistence (`app_index.bin`) and sub-millisecond delta calculation.
 */
object AppIndexerNative {

    private var libraryLoaded = false

    init {
        libraryLoaded = try {
            System.loadLibrary("netmeter_app_indexer")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun isAvailable(): Boolean = libraryLoaded

    fun loadSnapshot(cachePath: String): Boolean {
        if (!libraryLoaded) return false
        return try {
            nativeLoadSnapshot(cachePath)
        } catch (_: Exception) {
            false
        }
    }

    fun saveSnapshot(cachePath: String): Boolean {
        if (!libraryLoaded) return false
        return try {
            nativeSaveSnapshot(cachePath)
        } catch (_: Exception) {
            false
        }
    }

    fun computeDelta(
        packages: Array<String>,
        versionCodes: LongArray,
        updateTimes: LongArray
    ): DeltaResult {
        if (!libraryLoaded) {
            return DeltaResult(addedOrUpdatedPackages = packages.toList(), removedCount = 0)
        }
        val delta = nativeComputeDelta(packages, versionCodes, updateTimes)
        val removed = nativeGetLastRemovedCount()
        return DeltaResult(
            addedOrUpdatedPackages = delta.toList(),
            removedCount = removed
        )
    }

    fun upsertApps(apps: List<InstalledApp>) {
        if (!libraryLoaded || apps.isEmpty()) return
        val n = apps.size
        val packages = Array(n) { apps[it].packageName }
        val appNames = Array(n) { apps[it].appName }
        val versionNames = Array(n) { apps[it].versionName ?: "" }
        val versionCodes = LongArray(n) { apps[it].versionCode }
        val lastUpdateTimes = LongArray(n) { apps[it].lastUpdateTime }
        val firstInstallTimes = LongArray(n) { apps[it].firstInstallTime }
        val isSystemApps = BooleanArray(n) { apps[it].isSystemApp }
        val isLaunchables = BooleanArray(n) { apps[it].isLaunchable }
        val targetSdks = IntArray(n) { apps[it].targetSdkVersion ?: 0 }
        val minSdks = IntArray(n) { apps[it].minSdkVersion ?: 0 }
        val sourceDirs = Array(n) { apps[it].sourceDir ?: "" }
        val apkSizeBytes = LongArray(n) { apps[it].apkSizeBytes }

        nativeUpsertApps(
            packages = packages,
            appNames = appNames,
            versionNames = versionNames,
            versionCodes = versionCodes,
            lastUpdateTimes = lastUpdateTimes,
            firstInstallTimes = firstInstallTimes,
            isSystemApps = isSystemApps,
            isLaunchables = isLaunchables,
            targetSdks = targetSdks,
            minSdks = minSdks,
            sourceDirs = sourceDirs,
            apkSizeBytes = apkSizeBytes
        )
    }

    fun getAllApps(): List<InstalledApp> {
        if (!libraryLoaded) return emptyList()
        return parseAppsJson(nativeGetAllApps())
    }

    fun searchApps(query: String, filterType: Int): List<InstalledApp> {
        if (!libraryLoaded) return emptyList()
        return parseAppsJson(nativeSearchApps(query, filterType))
    }

    private fun parseAppsJson(json: String): List<InstalledApp> {
        if (json.isBlank() || json == "[]") return emptyList()
        return try {
            val array = JSONArray(json)
            val result = ArrayList<InstalledApp>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val targetSdk = obj.optInt("targetSdk", 0).takeIf { it > 0 }
                val minSdk = obj.optInt("minSdk", 0).takeIf { it > 0 }
                val verName = obj.optString("versionName", "").takeIf { it.isNotEmpty() }
                val srcDir = obj.optString("sourceDir", "").takeIf { it.isNotEmpty() }
                result.add(
                    InstalledApp(
                        packageName = obj.getString("packageName"),
                        appName = obj.getString("appName"),
                        isSystemApp = obj.optBoolean("isSystemApp", false),
                        versionName = verName,
                        versionCode = obj.optLong("versionCode", 0L),
                        isLaunchable = obj.optBoolean("isLaunchable", false),
                        targetSdkVersion = targetSdk,
                        minSdkVersion = minSdk,
                        firstInstallTime = obj.optLong("firstInstallTime", 0L),
                        lastUpdateTime = obj.optLong("lastUpdateTime", 0L),
                        sourceDir = srcDir,
                        apkSizeBytes = obj.optLong("apkSizeBytes", 0L)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private external fun nativeLoadSnapshot(cachePath: String): Boolean
    private external fun nativeSaveSnapshot(cachePath: String): Boolean
    private external fun nativeComputeDelta(
        packages: Array<String>,
        versionCodes: LongArray,
        updateTimes: LongArray
    ): Array<String>
    private external fun nativeGetLastRemovedCount(): Int
    private external fun nativeUpsertApps(
        packages: Array<String>,
        appNames: Array<String>,
        versionNames: Array<String>,
        versionCodes: LongArray,
        lastUpdateTimes: LongArray,
        firstInstallTimes: LongArray,
        isSystemApps: BooleanArray,
        isLaunchables: BooleanArray,
        targetSdks: IntArray,
        minSdks: IntArray,
        sourceDirs: Array<String>,
        apkSizeBytes: LongArray
    )
    private external fun nativeGetAllApps(): String
    private external fun nativeSearchApps(query: String, filterType: Int): String
}
