# Productivity Tracker

A local-first Android app that keeps your **three most important goals** at the center of the day, and puts a gate in front of distracting apps until the habits and actions that move those goals forward are done.

Everything is stored on the device. The app has **no internet permission**.

## Features

### Today
- A single **Big 3 card** containing the three active goals, ordered by priority.
- Each goal shows a weight out of 10 with an accent that scales with its importance.
- Check off actions directly from Today.
- A 52-week calendar heatmap shades each day by the percentage of actions completed.
- Morning and night habit progress, free-time goals, and self-messages sit below the Big 3 in quieter, narrower cards.

### Goals
- **Bank**: keep future goals parked without cluttering Today.
- **Achieved**: read-only history of completed goals.
- Goal lifecycle with priority editing (active priorities sum to 10, max three active goals).
- Categories and rewards.

### Habits and routines
- Morning, night, and other habits with daily check-offs.
- A 52-week calendar heatmap shading each day by the percentage of due habits completed.
- Custom routines (groups of habits).
- Morning and night sections are also available as built-in routines in gate rules.

### App gates
- Put a gate on any launchable app.
- Requirements can be a single habit, a routine (morning, night, or custom), or an action under an active Big 3 goal.
- A full-screen accessibility overlay lists what is still missing.
- **Emergency bypass**: five taps on the top-left dot unlock the app silently for a configurable window (default 10 minutes, 1–120 in Settings) using a shared daily quota of attempts across all gated apps (default 3 per day, 0–20 in Settings). The overlay shows attempts left today; at 0 the bypass does nothing. When the window expires, requirements are checked again; tab switches and system gestures do not re-lock it early.
- Optional unlock/relock times and daily re-lock.

### Review and recovery
- **Weekly review** comparing declared priorities with what was actually checked.
- Imbalance flags when declared and actual effort differ by more than 25 percentage points.
- Goal time windows with a “days left” callout.
- Hiatus detection when you miss a day, with a non-blocking re-entry card.

### Reminders and backup
- Optional single daily 5:00 reminder, off by default.
- JSON export and import through the system file picker, covering every table.

## Design

The interface takes cues from the Forest productivity app: warm cream surfaces, deep forest greens, rounded cards, and calm spacing. The accent color `rgb(242, 151, 32)` is used for priorities, the Big 3 marker, and small highlights.

## Build

Requirements:

- JDK 17
- Android SDK with `compileSdk 37` and build tools `36.0.0`
- `local.properties` pointing at your SDK (`sdk.dir=...`)

Useful commands, run from `app/`:

```bash
./gradlew testDebugUnitTest          # unit tests
./gradlew assembleDebug              # debug APK
./gradlew checkNoInternetDebug checkNoNetworkDependenciesDebug
```

The APK is written to:

```
build/outputs/apk/debug/productivity-debug.apk
```

Install it with:

```bash
adb install -r build/outputs/apk/debug/productivity-debug.apk
```

## Project structure

```
app/src/main/java/com/benchmon/productivity/
├── core/       Clock and logical-day handling
├── data/       Room entities, DAOs, repositories
├── domain/     Pure models and rules (Big 3, gates, time windows, review)
├── gate/       Accessibility service, overlay, bypass tracking
├── notify/     Daily reminder, alarm, boot receiver
├── backup/     Versioned JSON codec
└── ui/         Compose screens and the Forest theme
```

## Privacy and permissions

- The database is a local Room/SQLite file. Uninstalling the app removes it.
- Export creates a plain JSON file wherever you choose through the system picker.
- No accounts, analytics, or network calls.

Permissions requested:

- **Accessibility service** — detects when a gated app opens and draws the requirement overlay.
- **Display over other apps** — fallback overlay if the accessibility overlay is unavailable.
- **Notifications** — only for the optional 5:00 reminder.
- **Receive boot completed** — re-schedules the reminder after a restart.

The build fails if the merged manifest declares `android.permission.INTERNET` or if a known networking library appears on the runtime classpath.

## Tests

90 unit tests cover goal rules, gate evaluation, timed and quota-limited bypass behavior, heatmaps, schedules, time windows, weekly review, notifications, and backup round-trips.
