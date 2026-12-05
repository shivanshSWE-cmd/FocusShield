# FocusShield v2.0 — Adaptive Study Execution, Anti-Doomscroll & Cognitive Retention

FocusShield v2.0 is an offline-first Android productivity, study execution, and anti-doomscroll enforcement system tailored for **Samsung Galaxy (One UI 9.0 / Android 17)** with a strict AMOLED `#000000` design system.

## Downloading & Updating from GitHub Releases
1. On your phone, open **https://github.com/shivanshSWE-cmd/FocusShield/releases/latest**
2. Download **`FocusShield-v2.0.0.apk`** and tap to install over your existing FocusShield install (keeps `applicationId = com.focusshield.app` so tasks and data migrate cleanly via Room `MIGRATION_1_2`).

---

## What's Fixed & Upgraded in v2.0
### Auto-Lock Scroll Threshold Fix (`ScrollGuardAccessibilityService`)
- **Fixed premature dwell reset:** Replaced the strict `4.5s` reset with a **15-second dwell decay** so pausing briefly to read a post or watch a clip does not reset your accumulated scroll timer.
- **Fixed missed ViewPager2 / Compose / Chrome scroll events:** No longer drops `TYPE_VIEW_SCROLLED` events when `scrollDeltaY == 0` or `-1`, and samples throttled `TYPE_WINDOW_CONTENT_CHANGED` events on scrollable views.
- **Sliding 60s velocity window:** Triggers a lock if continuous scroll dwell reaches your threshold (`30s–120s`, default `45s`) **or** rapid flick velocity exceeds `18` scroll bursts/min.
- **IME / SystemUI resilience:** Transient Samsung Keyboard (`honeyboard`) and notification shade events no longer wipe active scroll tracking.

### v2.0 Modules
- **Module A — Multi-Layered Shield:**
  - `SHORTS_REELS_ONLY`: Surgical `AccessibilityNodeInfo` detection of YouTube Shorts & Instagram Reels (`GLOBAL_ACTION_BACK` + AMOLED toast; 3 blocks in 5 minutes escalates to a 12m lock).
  - `INTENT_GATE_5S`: 5-second breathing gate + 12-character study purpose for a 5-minute pass, followed by auto-lock.
  - `FULL_BLOCK` & `WHITELIST_STUDY_TOOL`: Full quarantine or zero-unlock Study Utility Dock.
  - **Escalating Cooldown Penalty:** Early aborts multiply same-day auto-locks (`1x -> 2x -> 4x`: 12m → 24m → 48m), resetting at `04:00 AM`.
- **Module B — Study Execution:** `12m Anti-Scroll Lock`, `25m Pomodoro`, `50m Deep Flow`, `45m Exam Sprint`, live **Cyber-Circuit** growth canvas, and draggable **Floating Countdown Pill (`MM:SS`)** when using whitelisted study utilities.
- **Module C — Cognitive Retention:** 3-Question Flashcard Unlock Gate, Quick Card & Bulk `|` / `::` importer, 12-Min Rapid Quiz (SM-2), automated Ebbinghaus spaced-repetition alarms (`+1d, +3d, +7d, +21d`), and **Morning Study Proof Alarm**.
- **Module D — One UI Integrations & Anti-Bypass:**
  - **Quick Settings Tile** (`FocusLockTileService`) showing live remaining time.
  - **Glance Home Screen Widget** (`FocusShieldGlanceWidget`) with 1-tap `Lock 12m`.
  - **Samsung Modes & Routines:** Supports `focusshield://action?type=lock&minutes=12&subject=DAA` and broadcast `com.shivansh.focusshield.ACTION_ROUTINE_LOCK`.
  - **Settings Tamper Guard:** Blocks App Info, Accessibility, Device Admin, and Date & Time settings while locked.

---

## One UI 9.0 / Android 17 Post-Install Setup (Sideloaded APK)
1. Tap **Settings > Accessibility > Installed apps > FocusShield Scroll Guard** once to trigger the Restricted Setting prompt, then dismiss.
2. Open **Settings > Apps > FocusShield > 3-dot menu (⋮) > Allow restricted settings**.
3. Open **FocusShield > Insights > One UI 9.0 Health Check** to verify Accessibility, Display Over Other Apps, Notifications, Exact Alarms, and **Battery > Unrestricted**.
