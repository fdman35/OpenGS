# OpenGS

**Minimalist grayscale Quick Settings tile & toggle for Android.**

[![Release](https://img.shields.io/github/v/release/fdman35/OpenGS?style=flat-square&color=111111)](https://github.com/fdman35/OpenGS/releases/latest)
[![Android](https://img.shields.io/badge/Android-7.0%E2%80%9316-111111?style=flat-square)](https://github.com/fdman35/OpenGS/releases/latest)
[![APK Size](https://img.shields.io/badge/APK-~23%20KB-111111?style=flat-square)](https://github.com/fdman35/OpenGS/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/fdman35/OpenGS/build.yml?style=flat-square&label=build)](https://github.com/fdman35/OpenGS/actions)
[![License: MIT](https://img.shields.io/badge/License-MIT-111111?style=flat-square)](LICENSE)

OpenGS does one thing: toggle your Android display between **color** and **grayscale (monochrome)** from your Quick Settings / Control Center or directly inside the app — with **zero background battery usage** and **no PC or ADB required on Android 15 & 16**.

---

## Download

Get the signed APK from **[Releases](https://github.com/fdman35/OpenGS/releases/latest)**.

---

## Why OpenGS?

- **One purpose:** Toggle system-wide grayscale on and off. Nothing else.
- **No ADB / No Root on Android 15 & 16:** Uses Android's official `ZenDeviceEffects` API (`AutomaticZenRule` with `INTERRUPTION_FILTER_ALL`) so you grant access with a single tap on-device — calls, alarms, and notifications are **never silenced**.
- **Zero background power usage:** Passive Quick Settings tile (`ACTIVE_TILE=false`). No background services, no accessibility services, no timers, no wakelocks, no internet access.
- **Ultra-lightweight (~23 KB):** Pure Java + Android Framework APIs with zero third-party dependencies (no AndroidX, Material, or Kotlin runtime bloat).
- **Works across OEMs:** Designed for Xiaomi **HyperOS** / MIUI, Samsung One UI, Pixel, and AOSP — from **Android 7.0 (API 24)** up to **Android 16 (API 36)**.

---

## Setup

### Android 15 & 16 (No PC / No ADB)

1. Install `OpenGS-v1.2.apk` from [Releases](https://github.com/fdman35/OpenGS/releases/latest).
2. Open **OpenGS** and tap **Grant Access**.
3. Enable **OpenGS** on the system *Do Not Disturb access* screen and return to the app. *(Notifications and calls remain completely unaffected.)*
4. Tap **Add to Control Center** (or edit your Quick Settings panel to add the **OpenGS** tile).

### Android 7.0 – 14 (or Optional Fallback on Any ROM)

Android 14 and earlier require a one-time `WRITE_SECURE_SETTINGS` grant via ADB (or root):

```bash
adb shell pm grant com.opengs.app android.permission.WRITE_SECURE_SETTINGS
```

> **HyperOS / MIUI note (ADB method only):** In *Developer Options*, enable both **USB debugging** and **USB debugging (Security settings)** before running the `adb` command. If `WRITE_SECURE_SETTINGS` is granted, OpenGS automatically uses Android's low-level display daltonizer directly.

---

## Permissions

| Permission | Purpose |
| --- | --- |
| `ACCESS_NOTIFICATION_POLICY` | Enables Android 15/16 `ZenDeviceEffects` grayscale without ADB or muting notifications. |
| `WRITE_SECURE_SETTINGS` | Optional fallback on Android 7–14 (or ROMs restricting `ZenDeviceEffects`) to toggle `accessibility_display_daltonizer`. |

OpenGS requests **no internet permission**, collects **zero data**, and runs **zero background processes**.

---

## Build from Source

Requires JDK 17+ and Android SDK 36:

```bash
./gradlew test assembleDebug
```

To build a signed release APK, set `OPENGS_KEYSTORE`, `OPENGS_KEYSTORE_PASS`, `OPENGS_KEY_ALIAS`, and `OPENGS_KEY_PASS` (or place them in a gitignored `keystore.properties` file) and run:

```bash
./gradlew assembleRelease
```

---

## License

[MIT](LICENSE)
