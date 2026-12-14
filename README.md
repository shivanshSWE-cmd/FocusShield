# FocusShield — Behavioral Detachment & Calm Focus Sanctuary (v4.0)

FocusShield is a low-arousal, eye-comfort Android focus sanctuary and Anti-Hook doomscroll blocker for **Samsung Galaxy (One UI 9.0 / Android 17)**.

## Download & Update from GitHub Releases
1. On your phone, open **https://github.com/shivanshSWE-cmd/FocusShield/releases/latest**
2. Download **`FocusShield-v4.0.0.apk`** and tap to install.

---

## What's New in v4.0 (Behavioral Detachment Overhaul)
- **Psychological Eye-Comfort Palette:** Deep Matte Obsidian (`#111315`), Warm Slate (`#191C20`), Calm Sage Green (`#7FB069`), Warm Sand Amber (`#D4A373`), and Warm Alabaster text (`#ECE8E1`) — zero harsh red badges.
- **Anti-Hook Mindful Pause Gate:** Intercepts short-form feeds (Reels, Shorts, TikTok, Spotlight) with a translucent 4s inhale/exhale breathing circle, rewards **+15 XP** for returning to focus, or requires a continuous **4-second haptic press-and-hold** to proceed.
- **5-Stage Evolving Tree Companion & Health:** Grows across 5 stages (*Seed & Sprout → Young Sapling → Rooted Tree → Flourishing Canopy → Blossom Elder Tree*) with Focus XP tiers (*Novice → Deep Worker → Monk Mode → Flow Master*), fireflies, blossoms, and tree health reactivity.
- **Present Sessions & Beast Mode:** Launch 12m/15m/25m/45m/60m sessions; **Beast Mode** disables early exit and locks Settings/Accessibility revocation until `00:00`.
- **Daily App Caps, Scheduled Windows & Accountability SMS:** Configure daily minute + open caps per distraction app, recurring block windows (e.g., *Sleep Sanctuary 11 PM–6:30 AM*), and opt-in local SMS alerts via `SmsManager`.
- **3-Tab Minimalist UI:** **Sanctuary**, **Shield**, and **Recall & Insights** (spaced-repetition cards, 7-day stacked Study vs. Scroll chart, 24-hour urge heatmap, and JOMO recaps).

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
