#include <jni.h>
#include <string>
#include <vector>
#include <unordered_map>
#include <unordered_set>
#include <algorithm>
#include <shared_mutex>
#include <mutex>
#include <fstream>
#include <cstdio>
#include <cstdint>
#include <android/log.h>

#define TAG "AppIndexerNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

struct NativeAppRecord {
    std::string packageName;
    std::string appName;
    std::string versionName;
    int64_t versionCode = 0;
    int64_t lastUpdateTime = 0;
    int64_t firstInstallTime = 0;
    bool isSystemApp = false;
    bool isLaunchable = false;
    int32_t targetSdk = 0;
    int32_t minSdk = 0;
    std::string sourceDir;
    int64_t apkSizeBytes = 0;
};

static std::unordered_map<std::string, NativeAppRecord> g_appIndex;
static std::shared_mutex g_appIndexMutex;
static int32_t g_lastRemovedCount = 0;

static constexpr uint32_t SNAPSHOT_MAGIC = 0x4E4D4149; // "NMAI"
static constexpr uint32_t SNAPSHOT_VERSION = 1;

static std::string jstringToStd(JNIEnv* env, jstring jstr) {
    if (!jstr) return "";
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return "";
    std::string result(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return result;
}

static std::string toLowerAscii(const std::string& input) {
    std::string out = input;
    std::transform(out.begin(), out.end(), out.begin(), [](unsigned char c) {
        return static_cast<char>(std::tolower(c));
    });
    return out;
}

static std::string escapeJson(const std::string& input) {
    std::string out;
    out.reserve(input.size() + 8);
    for (unsigned char c : input) {
        switch (c) {
            case '"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\b': out += "\\b"; break;
            case '\f': out += "\\f"; break;
            case '\n': out += "\\n"; break;
            case '\r': out += "\\r"; break;
            case '\t': out += "\\t"; break;
            default:
                if (c >= 0x20) out += static_cast<char>(c);
                break;
        }
    }
    return out;
}

static void writeString(std::ofstream& out, const std::string& str) {
    uint32_t len = static_cast<uint32_t>(str.size());
    out.write(reinterpret_cast<const char*>(&len), sizeof(len));
    if (len > 0) out.write(str.data(), len);
}

static bool readString(std::ifstream& in, std::string& str) {
    uint32_t len = 0;
    if (!in.read(reinterpret_cast<char*>(&len), sizeof(len))) return false;
    if (len > 65536) return false;
    str.resize(len);
    if (len > 0 && !in.read(&str[0], len)) return false;
    return true;
}

static std::string serializeRecordsToJson(const std::vector<const NativeAppRecord*>& records) {
    std::string json;
    json.reserve(records.size() * 220 + 16);
    json += "[";
    for (size_t i = 0; i < records.size(); ++i) {
        const NativeAppRecord* r = records[i];
        if (i > 0) json += ",";
        json += "{\"packageName\":\"";
        json += escapeJson(r->packageName);
        json += "\",\"appName\":\"";
        json += escapeJson(r->appName);
        json += "\",\"versionName\":\"";
        json += escapeJson(r->versionName);
        json += "\",\"versionCode\":";
        json += std::to_string(r->versionCode);
        json += ",\"lastUpdateTime\":";
        json += std::to_string(r->lastUpdateTime);
        json += ",\"firstInstallTime\":";
        json += std::to_string(r->firstInstallTime);
        json += ",\"isSystemApp\":";
        json += (r->isSystemApp ? "true" : "false");
        json += ",\"isLaunchable\":";
        json += (r->isLaunchable ? "true" : "false");
        json += ",\"targetSdk\":";
        json += std::to_string(r->targetSdk);
        json += ",\"minSdk\":";
        json += std::to_string(r->minSdk);
        json += ",\"sourceDir\":\"";
        json += escapeJson(r->sourceDir);
        json += "\",\"apkSizeBytes\":";
        json += std::to_string(r->apkSizeBytes);
        json += "}";
    }
    json += "]";
    return json;
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_devson_netmeter_core_data_nativeindex_AppIndexerNative_nativeLoadSnapshot(
        JNIEnv* env, jobject, jstring cachePath) {
    std::string path = jstringToStd(env, cachePath);
    if (path.empty()) return JNI_FALSE;

    std::ifstream in(path, std::ios::binary);
    if (!in.is_open()) return JNI_FALSE;

    uint32_t magic = 0;
    uint32_t version = 0;
    uint32_t count = 0;
    if (!in.read(reinterpret_cast<char*>(&magic), sizeof(magic)) ||
        !in.read(reinterpret_cast<char*>(&version), sizeof(version)) ||
        !in.read(reinterpret_cast<char*>(&count), sizeof(count))) {
        return JNI_FALSE;
    }

    if (magic != SNAPSHOT_MAGIC || version != SNAPSHOT_VERSION || count > 50000) {
        return JNI_FALSE;
    }

    std::unordered_map<std::string, NativeAppRecord> loaded;
    loaded.reserve(count);

    for (uint32_t i = 0; i < count; ++i) {
        NativeAppRecord rec;
        uint8_t sysFlag = 0;
        uint8_t launchFlag = 0;
        if (!readString(in, rec.packageName)) return JNI_FALSE;
        if (!readString(in, rec.appName)) return JNI_FALSE;
        if (!readString(in, rec.versionName)) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&rec.versionCode), sizeof(rec.versionCode))) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&rec.lastUpdateTime), sizeof(rec.lastUpdateTime))) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&rec.firstInstallTime), sizeof(rec.firstInstallTime))) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&sysFlag), sizeof(sysFlag))) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&launchFlag), sizeof(launchFlag))) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&rec.targetSdk), sizeof(rec.targetSdk))) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&rec.minSdk), sizeof(rec.minSdk))) return JNI_FALSE;
        if (!readString(in, rec.sourceDir)) return JNI_FALSE;
        if (!in.read(reinterpret_cast<char*>(&rec.apkSizeBytes), sizeof(rec.apkSizeBytes))) return JNI_FALSE;

        rec.isSystemApp = (sysFlag != 0);
        rec.isLaunchable = (launchFlag != 0);
        if (!rec.packageName.empty()) {
            loaded[rec.packageName] = std::move(rec);
        }
    }

    std::unique_lock<std::shared_mutex> lock(g_appIndexMutex);
    g_appIndex = std::move(loaded);
    LOGI("Loaded %zu app records from snapshot", g_appIndex.size());
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_devson_netmeter_core_data_nativeindex_AppIndexerNative_nativeSaveSnapshot(
        JNIEnv* env, jobject, jstring cachePath) {
    std::string path = jstringToStd(env, cachePath);
    if (path.empty()) return JNI_FALSE;

    std::string tmpPath = path + ".tmp";
    std::ofstream out(tmpPath, std::ios::binary | std::ios::trunc);
    if (!out.is_open()) {
        LOGE("Failed to open temp snapshot for writing: %s", tmpPath.c_str());
        return JNI_FALSE;
    }

    std::shared_lock<std::shared_mutex> lock(g_appIndexMutex);
    uint32_t magic = SNAPSHOT_MAGIC;
    uint32_t version = SNAPSHOT_VERSION;
    uint32_t count = static_cast<uint32_t>(g_appIndex.size());

    out.write(reinterpret_cast<const char*>(&magic), sizeof(magic));
    out.write(reinterpret_cast<const char*>(&version), sizeof(version));
    out.write(reinterpret_cast<const char*>(&count), sizeof(count));

    for (const auto& kv : g_appIndex) {
        const NativeAppRecord& rec = kv.second;
        uint8_t sysFlag = rec.isSystemApp ? 1 : 0;
        uint8_t launchFlag = rec.isLaunchable ? 1 : 0;
        writeString(out, rec.packageName);
        writeString(out, rec.appName);
        writeString(out, rec.versionName);
        out.write(reinterpret_cast<const char*>(&rec.versionCode), sizeof(rec.versionCode));
        out.write(reinterpret_cast<const char*>(&rec.lastUpdateTime), sizeof(rec.lastUpdateTime));
        out.write(reinterpret_cast<const char*>(&rec.firstInstallTime), sizeof(rec.firstInstallTime));
        out.write(reinterpret_cast<const char*>(&sysFlag), sizeof(sysFlag));
        out.write(reinterpret_cast<const char*>(&launchFlag), sizeof(launchFlag));
        out.write(reinterpret_cast<const char*>(&rec.targetSdk), sizeof(rec.targetSdk));
        out.write(reinterpret_cast<const char*>(&rec.minSdk), sizeof(rec.minSdk));
        writeString(out, rec.sourceDir);
        out.write(reinterpret_cast<const char*>(&rec.apkSizeBytes), sizeof(rec.apkSizeBytes));
    }

    out.flush();
    bool good = out.good();
    out.close();
    lock.unlock();

    if (!good) {
        std::remove(tmpPath.c_str());
        return JNI_FALSE;
    }

    if (std::rename(tmpPath.c_str(), path.c_str()) != 0) {
        std::remove(tmpPath.c_str());
        return JNI_FALSE;
    }

    LOGI("Saved %u app records to snapshot", count);
    return JNI_TRUE;
}

JNIEXPORT jobjectArray JNICALL
Java_com_devson_netmeter_core_data_nativeindex_AppIndexerNative_nativeComputeDelta(
        JNIEnv* env,
        jobject,
        jobjectArray packages,
        jlongArray versionCodes,
        jlongArray updateTimes) {
    jsize len = env->GetArrayLength(packages);
    jlong* vCodes = env->GetLongArrayElements(versionCodes, nullptr);
    jlong* uTimes = env->GetLongArrayElements(updateTimes, nullptr);

    std::unordered_set<std::string> currentSet;
    currentSet.reserve(static_cast<size_t>(len));
    std::vector<std::string> deltaPackages;

    {
        std::unique_lock<std::shared_mutex> lock(g_appIndexMutex);
        for (jsize i = 0; i < len; ++i) {
            auto jPkg = static_cast<jstring>(env->GetObjectArrayElement(packages, i));
            std::string pkg = jstringToStd(env, jPkg);
            if (jPkg) env->DeleteLocalRef(jPkg);
            if (pkg.empty()) continue;

            currentSet.insert(pkg);
            int64_t vCode = static_cast<int64_t>(vCodes[i]);
            int64_t uTime = static_cast<int64_t>(uTimes[i]);

            auto it = g_appIndex.find(pkg);
            if (it == g_appIndex.end() ||
                it->second.versionCode != vCode ||
                it->second.lastUpdateTime != uTime) {
                deltaPackages.push_back(pkg);
            }
        }

        int32_t removed = 0;
        for (auto it = g_appIndex.begin(); it != g_appIndex.end();) {
            if (currentSet.find(it->first) == currentSet.end()) {
                it = g_appIndex.erase(it);
                ++removed;
            } else {
                ++it;
            }
        }
        g_lastRemovedCount = removed;
    }

    env->ReleaseLongArrayElements(versionCodes, vCodes, JNI_ABORT);
    env->ReleaseLongArrayElements(updateTimes, uTimes, JNI_ABORT);

    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray result = env->NewObjectArray(static_cast<jsize>(deltaPackages.size()), stringClass, nullptr);
    for (size_t i = 0; i < deltaPackages.size(); ++i) {
        jstring s = env->NewStringUTF(deltaPackages[i].c_str());
        env->SetObjectArrayElement(result, static_cast<jsize>(i), s);
        env->DeleteLocalRef(s);
    }
    return result;
}

JNIEXPORT jint JNICALL
Java_com_devson_netmeter_core_data_nativeindex_AppIndexerNative_nativeGetLastRemovedCount(
        JNIEnv*, jobject) {
    std::shared_lock<std::shared_mutex> lock(g_appIndexMutex);
    return g_lastRemovedCount;
}

JNIEXPORT void JNICALL
Java_com_devson_netmeter_core_data_nativeindex_AppIndexerNative_nativeUpsertApps(
        JNIEnv* env,
        jobject,
        jobjectArray packages,
        jobjectArray appNames,
        jobjectArray versionNames,
        jlongArray versionCodes,
        jlongArray lastUpdateTimes,
        jlongArray firstInstallTimes,
        jbooleanArray isSystemApps,
        jbooleanArray isLaunchables,
        jintArray targetSdks,
        jintArray minSdks,
        jobjectArray sourceDirs,
        jlongArray apkSizeBytes) {
    jsize len = env->GetArrayLength(packages);
    if (len <= 0) return;

    jlong* vCodes = env->GetLongArrayElements(versionCodes, nullptr);
    jlong* uTimes = env->GetLongArrayElements(lastUpdateTimes, nullptr);
    jlong* iTimes = env->GetLongArrayElements(firstInstallTimes, nullptr);
    jboolean* sysFlags = env->GetBooleanArrayElements(isSystemApps, nullptr);
    jboolean* launchFlags = env->GetBooleanArrayElements(isLaunchables, nullptr);
    jint* tSdks = env->GetIntArrayElements(targetSdks, nullptr);
    jint* mSdks = env->GetIntArrayElements(minSdks, nullptr);
    jlong* sizes = env->GetLongArrayElements(apkSizeBytes, nullptr);

    {
        std::unique_lock<std::shared_mutex> lock(g_appIndexMutex);
        for (jsize i = 0; i < len; ++i) {
            auto jPkg = static_cast<jstring>(env->GetObjectArrayElement(packages, i));
            auto jName = static_cast<jstring>(env->GetObjectArrayElement(appNames, i));
            auto jVer = static_cast<jstring>(env->GetObjectArrayElement(versionNames, i));
            auto jSrc = static_cast<jstring>(env->GetObjectArrayElement(sourceDirs, i));

            NativeAppRecord rec;
            rec.packageName = jstringToStd(env, jPkg);
            rec.appName = jstringToStd(env, jName);
            rec.versionName = jstringToStd(env, jVer);
            rec.versionCode = static_cast<int64_t>(vCodes[i]);
            rec.lastUpdateTime = static_cast<int64_t>(uTimes[i]);
            rec.firstInstallTime = static_cast<int64_t>(iTimes[i]);
            rec.isSystemApp = (sysFlags[i] == JNI_TRUE);
            rec.isLaunchable = (launchFlags[i] == JNI_TRUE);
            rec.targetSdk = static_cast<int32_t>(tSdks[i]);
            rec.minSdk = static_cast<int32_t>(mSdks[i]);
            rec.sourceDir = jstringToStd(env, jSrc);
            rec.apkSizeBytes = static_cast<int64_t>(sizes[i]);

            if (jPkg) env->DeleteLocalRef(jPkg);
            if (jName) env->DeleteLocalRef(jName);
            if (jVer) env->DeleteLocalRef(jVer);
            if (jSrc) env->DeleteLocalRef(jSrc);

            if (!rec.packageName.empty()) {
                g_appIndex[rec.packageName] = std::move(rec);
            }
        }
    }

    env->ReleaseLongArrayElements(versionCodes, vCodes, JNI_ABORT);
    env->ReleaseLongArrayElements(lastUpdateTimes, uTimes, JNI_ABORT);
    env->ReleaseLongArrayElements(firstInstallTimes, iTimes, JNI_ABORT);
    env->ReleaseBooleanArrayElements(isSystemApps, sysFlags, JNI_ABORT);
    env->ReleaseBooleanArrayElements(isLaunchables, launchFlags, JNI_ABORT);
    env->ReleaseIntArrayElements(targetSdks, tSdks, JNI_ABORT);
    env->ReleaseIntArrayElements(minSdks, mSdks, JNI_ABORT);
    env->ReleaseLongArrayElements(apkSizeBytes, sizes, JNI_ABORT);
}

JNIEXPORT jstring JNICALL
Java_com_devson_netmeter_core_data_nativeindex_AppIndexerNative_nativeGetAllApps(
        JNIEnv* env, jobject) {
    std::shared_lock<std::shared_mutex> lock(g_appIndexMutex);
    std::vector<const NativeAppRecord*> records;
    records.reserve(g_appIndex.size());
    for (const auto& kv : g_appIndex) {
        records.push_back(&kv.second);
    }
    std::sort(records.begin(), records.end(), [](const NativeAppRecord* a, const NativeAppRecord* b) {
        return toLowerAscii(a->appName) < toLowerAscii(b->appName);
    });
    std::string json = serializeRecordsToJson(records);
    return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_devson_netmeter_core_data_nativeindex_AppIndexerNative_nativeSearchApps(
        JNIEnv* env, jobject, jstring query, jint filterType) {
    std::string q = toLowerAscii(jstringToStd(env, query));

    std::shared_lock<std::shared_mutex> lock(g_appIndexMutex);
    std::vector<const NativeAppRecord*> records;
    records.reserve(g_appIndex.size());
    for (const auto& kv : g_appIndex) {
        const NativeAppRecord& rec = kv.second;
        bool matchesFilter = true;
        if (filterType == 1) matchesFilter = !rec.isSystemApp;
        else if (filterType == 2) matchesFilter = rec.isSystemApp;
        else if (filterType == 3) matchesFilter = rec.isLaunchable;

        if (!matchesFilter) continue;

        if (!q.empty()) {
            if (toLowerAscii(rec.appName).find(q) == std::string::npos &&
                toLowerAscii(rec.packageName).find(q) == std::string::npos) {
                continue;
            }
        }
        records.push_back(&rec);
    }

    std::sort(records.begin(), records.end(), [](const NativeAppRecord* a, const NativeAppRecord* b) {
        return toLowerAscii(a->appName) < toLowerAscii(b->appName);
    });
    std::string json = serializeRecordsToJson(records);
    return env->NewStringUTF(json.c_str());
}

} // extern "C"
