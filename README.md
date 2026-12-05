# FocusShield — Study Task Reminder & Anti-Scroll Blocker

FocusShield is a native Android (`compileSdk = 37`, `targetSdk = 37`, `minSdk = 29`) productivity & anti-doomscroll app tailored for **Samsung Galaxy (One UI 9.0, Android 17, Build M366BXXS9CZK1)** with a true AMOLED `#000000` UI.

## Architecture Overview
- **UI:** Jetpack Compose (Material 3) with AMOLED Pitch-Black (`#000000`), Dark Slate cards (`#0D1117`), Neon Green (`#00E676`), Electric Cyan (`#00B0FF`), and Crimson (`#FF1744`).
- **Persistence:**
  - `Room` (`FocusShieldDatabase`) for daily study tasks (`StudyTaskEntity`) and lock audit logs (`LockLogEntity`).
  - `DataStore Preferences` (`PreferencesManager`) for lock expiration timestamps (`lockEndTimeEpochMillis`), selected target apps, scroll threshold (`30s–120s`), and emergency abort settings across force-stops and reboots.
- **Scheduling & Notifications:**
  - `StudyAlarmScheduler` uses `AlarmManager.setExactAndAllowWhileIdle()` for exact study alerts.
  - `DailyTaskReconcileWorker` (`WorkManager`) resets completed daily-recurring tasks and reconciles alarms.
  - `StudyAlarmReceiver` handles reminder firing and direct notification actions: **Mark Done** and **Start 12-Min Focus Lock**.
- **Dual-Layer Anti-Scroll Engine:**
  - **Layer 1 (`ScrollGuardAccessibilityService`):** Tracks continuous `TYPE_VIEW_SCROLLED` sessions in blacklisted apps (Instagram, YouTube, X/Twitter, Reddit, Chrome, plus any user-toggled apps). Exceeding the threshold triggers a 12-minute lock and executes `GLOBAL_ACTION_HOME`. During an active lock, it also blocks access to FocusShield's App Info and Accessibility Settings screens.
  - **Layer 2 (`FocusLockForegroundService` + `LockOverlayController`):** Runs a `specialUse` foreground service (`digital_wellbeing_focus_enforcement`) with a live `MM:SS` countdown notification and renders a non-dismissible `SYSTEM_ALERT_WINDOW` Compose overlay (`TYPE_APPLICATION_OVERLAY`), with `LockOverlayActivity` as a full-screen fallback.
  - **Reboot Recovery (`BootReceiver`):** Restores remaining lock countdowns and reschedules pending alarms on `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`.

---

## Downloading & Updating from GitHub Releases
1. On your Samsung Galaxy, open the **Releases** page:
   `https://github.com/shivanshSWE-cmd/FocusShield/releases/latest`
2. Download `FocusShield-v1.0.0.apk` (or the latest versioned `.apk`) and tap to install.
3. Future versions built with the same signing key & incremented `versionCode` install directly over the previous version without losing your study tasks or lock logs.

---

## Building the APK
Open `FocusShield/` in Android Studio (with Android SDK Platform 37 installed) or run:
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## One UI 9.0 / Android 17 Post-Install Setup (Sideloaded APK)

Because Android 15/16/17 restricts Accessibility & Notification Listener permissions for sideloaded APKs (`INSTALL_FAILED` / greyed-out toggle), follow these exact steps on your Samsung Galaxy after installing the APK:

### Step 1: Unlock "Restricted Settings" for FocusShield
1. Attempt to open **Settings > Accessibility > Installed apps > FocusShield Scroll Guard** once (Android will show *"Restricted setting — For your security, this setting is currently unavailable"*). Dismiss the dialog.
2. Open **Settings > Apps > FocusShield** (or tap **App Info** inside FocusShield's Permission Health Check screen).
3. Tap the **3-dot menu (⋮)** in the top-right corner of the **App info** screen.
4. Tap **Allow restricted settings** and authenticate with your fingerprint / PIN.

### Step 2: Enable Layer 1 — Accessibility Scroll Guard
1. Return to **Settings > Accessibility > Installed apps > FocusShield Scroll Guard**.
2. Toggle **On** and confirm **Allow** on the permission prompt.

### Step 3: Enable Layer 2 — Display Over Other Apps
1. In FocusShield's **Health Check** tab, tap **Grant Overlay** (or go to **Settings > Apps > Special access > Appear on top > FocusShield**).
2. Toggle **Allow permission**.

### Step 4: Grant Notifications & Exact Alarms
1. Tap **Allow Notifications** in FocusShield's **Health Check** tab.
2. Tap **Allow Alarms** (`Alarms & reminders`) and enable **Allow setting alarms and reminders**.

### Step 5: One UI 9.0 Battery & Memory Guardian Exemption (Critical)
1. In FocusShield's **Health Check** tab, tap **App Info** (under Step 05).
2. Go to **Battery** and select **Unrestricted** (do **not** leave it on *Optimized*).
3. *(Optional Samsung Good Guardians / Device Care)*: Open **Settings > Device care > Memory > Excluded apps** and add **FocusShield** so Memory Guardian never terminates the background guard.
4. *(Optional One UI Recent Apps Pin)*: Open Recents, tap the **FocusShield** app icon at the top of its card, and select **Keep open**.
