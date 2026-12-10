# FocusShield — Calm Study Focus & Smart Anti-Doomscroll (v3.1)

FocusShield is an eye-comfort, offline-first Android study companion and smart Reels/Shorts doomscroll guard for **Samsung Galaxy (One UI 9.0 / Android 17)**.

## Download & Update from GitHub Releases
1. On your phone, open **https://github.com/shivanshSWE-cmd/FocusShield/releases/latest**
2. Download **`FocusShield-v3.1.0.apk`** and tap to install.

---

## What's New in v3.1
- **Live BrainPill-Style Reels/Shorts Counter:** Displays a crisp, non-touchable floating counter pill (`X/8 Reels • Ys (Z today)`) while watching YouTube Shorts or Instagram Reels, plus persistent daily Reels/Shorts counts in **Home** and **Day Report** (resets automatically at midnight).
- **Daily-Growing Cute Potted Plant ("Sprout"):** Redesigned **Sprout** as a cute potted plant that visibly grows across 4 stages (`Tiny Seedling` -> `Young Sprout` -> `Leafy Plant` -> `Blooming Plant`) as you log daily study minutes and streaks.

## Core Design & Features (v3.0+)
- **Eye-Comfort Warm OLED Palette:** Deep Charcoal (`#121417`), Warm Slate (`#1B1F24`), Soft Sage Green (`#6BCB77`), Muted Sky Blue (`#64B5F6`), and Warm Coral (`#E57373`).
- **Sprout Companion Mascot:** Interactive animated potted plant mascot reacting to Idle, Focusing (soft glow + growing leaves), Reels Warning (worried drooping leaves), and Sleepy (falling leaf after early exit).
- **Smart Conditional Reels & Shorts Detection:**
  - Never blocks YouTube or Instagram on launch, and never interrupts long-form YouTube videos, search, or Instagram DMs.
  - Inspects `AccessibilityNodeInfo` for short-form vertical feeds (`reel_recycler`, `shorts_player`, `clips_viewer`, `reel_viewer`) and triggers a **12-Minute Scroll Lock** only after **>90s continuous Reels/Shorts scrolling** OR **>8 consecutive swipes within 2 minutes**.
- **Strict Phone Call + Single-App Whitelist:**
  - All system dialer / in-call packages (`com.samsung.android.incallui`, `com.samsung.android.dialer`, `com.android.server.telecom`, default `ROLE_DIALER`) stay completely unblocked.
  - Allows picking **1 non-scrolling utility app** (social, video, and browser apps are automatically disabled from selection) and collapses the lock overlay to a tiny top-corner pill while inside that app.
- **Simple Study, Coding & Quick 5–15m Reminders:** One-tap `+5 min`, `+10 min`, `+15 min` exact reminders (`AlarmManager.setExactAndAllowWhileIdle`) with **Done** and **Start 12m Lock** notification actions.
- **Important Questions Vault (`Recall`):** Starred Study & Coding Q&A vault with flashcard flip mode and optional 3-question early-unlock challenge.
- **Night Summary Report (`9:30 PM` + `Day Report`):** Combines `UsageStatsManager` daily phone screen time & scrolling time with FocusShield study minutes for an end-of-day **"How Was My Day?"** verdict.
