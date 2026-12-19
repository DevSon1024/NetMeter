<p align="center">
  <img src="Screenshots/NetMeter-Logo.png" alt="NetMeter Logo" width="120" />
</p>

<h1 align="center">NetMeter</h1>

<p align="center">
  <strong>A high-performance, privacy-focused native Android network traffic monitor, speed tester, and app/APK inspection utility.</strong>
</p>

---

## Overview

**NetMeter** (`com.devson.netmeter`) is built with **Kotlin**, **Jetpack Compose**, and **Material 3** to provide real-time visibility into your device's network usage, per-app bandwidth consumption, historical trends, connection speed, and installed app / APK internals, all processed **100% locally on-device** with zero analytics SDKs or background trackers.

---

## Download

<p align="center">
  <a href="https://netmeter.en.uptodown.com/android" title="Download NetMeter">
    <img src="https://stc.utdstc.com/img/mediakit/download-gio-big-b.png" alt="Download NetMeter on Uptodown" width="200" />
  </a>
</p>

<p align="center">
  <a href="https://github.com/DevSon1024/netmeter/releases/latest">
    <img src="https://img.shields.io/github/v/release/DevSon1024/netmeter?label=Download%20Latest%20APK&logo=github&style=for-the-badge" alt="Download Latest APK on GitHub" />
  </a>
</p>

---

## Key Features

- **Real-Time Dashboard:** Live overview of today's Wi-Fi and Mobile Data consumption, download/upload split, active connection status, and 4-hour activity timeline.
- **Per-App Network Usage:** Track per-app download, upload, and total traffic with period filters (Today, 7 Days, 30 Days, Custom), network type filters, and multi-user / shared UID resolution.
- **Network History & Trends:** Interactive daily bar and line charts with date-range filtering and local CSV export/share for usage history and speed test logs.
- **Internet Speed Test:** User-initiated HTTP latency, RFC 3550 jitter, download, and upload throughput tests with local history tracking.
- **App Inspector:** Browse installed user and system apps, inspect target/min SDK, permissions, storage stats, and copy package names or launch apps directly.
- **Offline APK Analyzer:** Inspect `.apk` files via Android's Storage Access Framework without installing, view metadata, permissions, components, binary `AndroidManifest.xml`, signing certificates, DEX/archive structure, and static security indicators, plus JSON report export.
- **Custom Material 3 Themes:** Six curated color palettes (*Cinematic*, *NetMeter Blue*, *Emerald*, *Sunset*, *Rose*, *Midnight*), Light/Dark/System modes, AMOLED pure-black dark mode, and Android 12+ Dynamic Color.

---

## Screenshots

| Dashboard | App Usage | Network History |
| :---: | :---: | :---: |
| <img src="Screenshots/1-Dashaboard.jpg" alt="Dashboard" width="240" /> | <img src="Screenshots/2-AppUsage%20Scree.jpg" alt="App Usage" width="240" /> | <img src="Screenshots/3-HistoryScreen.jpg" alt="History" width="240" /> |

| Speed Test | App Inspector |
| :---: | :---: |
| <img src="Screenshots/4-InternetSpeedTestScreen.jpg" alt="Speed Test" width="240" /> | <img src="Screenshots/5-AppInspector.jpg" alt="App Inspector" width="240" /> |

---

## Technical Stack & Architecture

- **Language:** Kotlin 2.2.10
- **UI Toolkit:** Jetpack Compose with Material 3 (Compose BOM `2026.02.01`)
- **Minimum SDK:** 26 (Android 8.0 Oreo)
- **Compile / Target SDK:** 37
- **Build System:** Android Gradle Plugin 9.4.1 + Gradle 9.6.0
- **Version Catalog:** `gradle/libs.versions.toml`
- **Architecture:** Single `:app` module with feature-based MVVM + Repository pattern and lifecycle-aware `ViewModel`s

---

## Build Variants & Dual Installation

Debug and Release builds use distinct application IDs so both can be installed side by side on the same device without conflicts:

| Build Type | Package Name (`applicationId`) | App Label | Version Name |
| :--- | :--- | :--- | :--- |
| **Debug** | `com.devson.netmeter.debug` | `NetMeter Beta` | `1.0.0-beta` |
| **Release** | `com.devson.netmeter` | `NetMeter` | `1.0.0` |

---

## Keystore & Signing Configuration

Release APKs are signed via `keystore.properties` (excluded from version control):

```properties
storeFile=../netmeter-keystore.jks
storePassword=your_password
keyAlias=netmeter-key0
keyPassword=your_password
```

Credentials are dynamically loaded in `app/build.gradle.kts` without hardcoding secrets in source files.

---

## Getting Started & Build Commands

### Prerequisites
- JDK 17+ (or JDK 23)
- Android SDK with Platforms 26 through 37

### 1. Build Debug APKs
```bash
./gradlew assembleDebug
```
Outputs per-ABI and universal APKs in `app/build/outputs/apk/debug/`.

### 2. Build Release APKs (R8 Minified + Resource Shrunk)
```bash
./gradlew assembleRelease
```
Outputs signed, R8-minified per-ABI (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) and `universal` APKs in `app/build/outputs/apk/release/`.

### 3. Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### 4. Install onto Device or Emulator
```bash
# Debug version (NetMeter Beta)
adb install -r app/build/outputs/apk/debug/NetMeter-debug-universal-v1.0.0-beta.apk

# Release version (NetMeter)
adb install -r app/build/outputs/apk/release/NetMeter-release-arm64-v8a-v1.0.0.apk
```
