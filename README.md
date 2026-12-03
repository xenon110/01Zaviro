<div align="center">

# `O | zaviro`

**Privacy-First Attention Intelligence for Android**

*Screen time totals tell you how long you stared at glass. **zaviro** shows you why your focus broke—and how to take it back.*

[![Platform](https://img.shields.io/badge/Platform-Android%2010%2B%20(API%2029%E2%80%9335)-269B72?style=flat-square)](#tech-stack)
[![Language](https://img.shields.io/badge/Kotlin-2.0.21-5B65E8?style=flat-square&logo=kotlin&logoColor=white)](#tech-stack)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-5B65E8?style=flat-square)](#tech-stack)
[![Privacy](https://img.shields.io/badge/Cloud%20Tracking-Zero%20%7C%20100%25%20Local-A84222?style=flat-square)](#privacy--security)

</div>

---

## Why zaviro?

Traditional digital wellbeing apps stop at *"You spent 5h 12m on your phone."*  
**zaviro** transforms raw Android `UsageEvents` into **observable behavioural intelligence**—tracking app openings, micro-sessions, app-to-app transitions, distraction loops, and uninterrupted focus blocks, **100% on your device**.

---

## Core Features

| Area | What zaviro Tracks & Visualizes |
|---|---|
| **4 Simple App Groups** | Classify every installed app into **Productive**, **Normal**, **Social**, or **Distraction** with 1-tap bulk editing. |
| **Today Dashboard** | Circular **Attention Score (0–100)**, 4-color *"Where your attention went"* bar, interactive `12A–11P` hourly chart, Focus Points, and Stars. |
| **App Opening Behaviour** | Opening frequency, inter-opening gaps, short-session counts (`<2m`), rapid re-opens (`≤5m`), and first/last app of the day. |
| **Attention Patterns** | App-to-app transitions, repeated 3–4 app sequences (*e.g. Study → Instagram → Social*), switching hours, and an interactive **7-day distraction heatmap**. |
| **Detailed App Analytics** | Per-app session breakdown timeline (`#`, `Opened at`, `Duration`), 6-bucket duration distribution (`<30s` to `>30m`), historical trends, and daily warning limits. |
| **Weekly & Monthly Reports** | 7-day / 30-day report cards, WoW & MoM deltas, peak active hour & day, and **WHO / NIMHANS SHUT Clinic** healthy recreational benchmarks. |
| **Playful Smart Nudges** | Context-aware local notifications (*20m Reality Check*, *30m Study Praise*, *Midnight / Early-Morning Nudges*, and *Evening Discipline Praise*). |

---

## Privacy & Security

- **Zero Internet Permission:** `INTERNET` is not declared in `AndroidManifest.xml`—your usage data can never leave your device.
- **No Restricted Permissions:** Uses official `UsageStatsManager` + `UsageEvents` (no Accessibility Service, no Notification Listener, no `QUERY_ALL_PACKAGES`).
- **Auto-Pruning & Full Control:** All local Room SQLite data older than **30 days** is automatically deleted, with one-tap **CSV Export** and **Full Reset** anytime.
- **Backup Disabled:** `android:allowBackup="false"` prevents unencrypted cloud backups of your personal usage history.

---

## Architecture

```
UsageStatsManager (UsageEvents)
        │
        ▼
PulseMonitorService (10s active polling + Screen On/Off/Unlock BroadcastReceiver)
        │  + UsageSyncWorker (15m WorkManager fallback)
        ▼
SessionReconstructor ──▶ Midnight splitting, Home-Launcher filtering, Ongoing session tracking
        │
        ▼
Room SQLite (PulseDatabase) + DataStore (PreferencesManager)
        │
        ▼
AttentionAnalyzer ──▶ Attention Score, Sequences, Heatmaps, Opening Behaviour, WoW/MoM Reports
        │
        ▼
MainViewModel (StateFlow) ──▶ Jetpack Compose Material 3 Light UI
```

---

## Tech Stack

- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose + Material 3 + Navigation Compose
- **Architecture:** MVVM + Clean Architecture
- **Dependency Injection:** Hilt
- **Local Persistence:** Room SQLite + Preferences DataStore
- **Background Processing:** Foreground Service (`dataSync`) + WorkManager
- **Testing:** JUnit 4 (`PulseEngineTest`) + Compose UI Tests (`PulseUiTest`)

---

## Quick Start

### 1. Run on Connected Phone or Emulator (1 Command)
```powershell
npm run android
```
*(Automatically boots your emulator if none is running, or targets your USB-connected phone, builds the debug APK, installs, and launches **zaviro**.)*

### 2. Useful Commands
```powershell
npm run clean   # Clean reinstall & launch from onboarding
npm run logs    # Launch and stream live app logcat
npm test        # Run domain & analytics unit tests
```

### 3. Manual Gradle Build
```powershell
./gradlew :app:testReleaseUnitTest :app:assembleDebug
```

---

<div align="center">

**Built with focus by [@xenon110](https://github.com/xenon110)**  
*Know your attention. Take it back.*

</div>
