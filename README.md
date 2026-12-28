# Barcelona 2

Native **Jetpack Compose** FC Barcelona companion app & customizable **3D frosted-glass home-screen widget suite** for the **2026–27** season — all times in **IST (`Asia/Kolkata`)**.

Installs **side-by-side** with the original `Barcelona FC` app (`applicationId: com.barcelonafc.v2`, deep-link scheme `barcelona2://match?id=<id>`).

## Download APK
Grab the latest APK from [GitHub Releases](https://github.com/raghulgit001/barcelona-2/releases/tag/latest) (`barcelona-2.apk`).

## What's New in Barcelona 2
- **100% Native Jetpack Compose UI** — instant cold start, smooth scrolling, zero WebView/CDN failures, offline-first JSON feed (`assets/barcelona_data.json` + optional sync from `data/live_feed.json`).
- **3 Customizable 3D Frosted-Glass Home-Screen Widgets:**
  - **`4×2` Match Card:** Both real club crests, competition, live IST countdown / LIVE progress bar / FT score + scorers, venue, and 24-hour post-match result hold.
  - **`4×1` Compact Bar:** Sleek single-row ticker with both crests, competition + IST kickoff, and countdown or score.
  - **`2×2` Form & Rank:** La Liga position, points gap, winning streak, 5-game form, and next fixture preview.
- **In-App Widget Lab (`Widgets` tab):**
  - Live frosted-glass preview over wallpaper backdrop
  - Glass Opacity slider (`20%–85%`) & 4 tints (`Minimal Glass`, `Blaugrana`, `Midnight`, `Light Frost`)
  - Lifecycle Phase Tester (`Real Clock`, `Pre-Match`, `LIVE 78'`, `24h Result`, `After 24h`)
  - Morning Spoiler Blur, Venue toggle, FT Scorers toggle, Compact Countdown toggle
  - 1-tap **Pin to Home Screen** buttons
  - **Sync Feed** (`data/live_feed.json`) & **Check Updates** (GitHub Releases API)
- **Match Center (`Match` tab):** Availability watch strip, India broadcast info, live 1s IST countdown, fan poll, Momentum chart, tactical Lineups pitch with modal player sheet, filtered Commentary, split Stats + xG Shot Map, and H2H.
- **Fixtures (`Fixtures` tab):** Filterable calendar with real crests, spoiler-free mode, and 1-tap **Add to Calendar** (`CalendarContract`).
- **Tables & Squad (`Tables` tab):** 4-front season roadmap, La Liga & UCL standings, season leaders, 2026 calendar-year highlights, and position-filtered squad list.
- **29 real transparent PNG club crests** bundled offline in `res/drawable-xxhdpi/`.

## Reliability & State Machine
- **Pure Kotlin [`MatchStateMachine`](app/src/main/java/com/barcelonafc/v2/data/MatchStateMachine.kt)** with JUnit unit tests covering pre-match countdown, AET `finishedAtMillis` 24-hour holds, `POSTP`/`CANC` skipping, IST midnight conversion, and demo overrides.
- **Crash-safe widget updates:** Uses plain `TextView` countdowns (never stuck OEM `<Chronometer>`), non-exact `AlarmManager.set()` inside `try/catch` (no Android 12–16 `SecurityException`), and separate `AppWidgetProvider` classes with `android:previewLayout` so every widget size appears cleanly in the Android widget picker.

## Data Notes
- Verified snapshot as of **27 Dec 2026** (La Liga 1st, 51 pts; UCL 2nd, 15 pts; 12-game winning streak; next fixture **Espanyol vs FC Barcelona**, Sun 03 Jan 2027 · 01:30 AM IST).
- Player ratings, momentum wave, xG shot locations, and play-by-play commentary are illustrative where not published in open summaries.
- Updating `data/live_feed.json` on `main` allows users to sync fresh fixtures/results in-app via **Widgets → Sync Feed**.
