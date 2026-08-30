# Alitheia's Read

A bookshelf library app (Android, Kotlin + Jetpack Compose, Material 3). Import
books from device storage (SAF file picker) or search a free API (Open Library).
Per book: rating, notes, favorites, reading progress. Read
in-app: plain text + PDF.

## Stack

- Kotlin 2.2.10, AGP 9.3.1, Gradle 9.5.0 (wrapper), Compose BOM 2025.12.00
- Single Activity, all-Jetpack-Compose, Material 3
- Room (local DB), Retrofit + kotlinx-serialization (Open Library), Coil (covers)
- Package: `com.miz.alitheiasread`

## Package map

```
app/src/main/java/com/miz/alitheiasread/
  MainActivity.kt              # entry; NavigationSuiteScaffold + NavHost
  ui/theme/                    # Color.kt, Theme.kt, Type.kt, ThemeStore (dark mode)
  ui/settings/                 # theme toggle, about
  ui/library/                  # bookshelf (spines), search/filter, file import, manual add
  ui/search/                   # Open Library search -> add to library
  ui/detail/                   # rating, review, note, status, reading log, memos
  ui/reader/                   # txt + PDF reader
  ui/timer/                    # reading session timer (start/pause/stop + pages)
  ui/timeline/                 # streak, monthly calendar, reading-log feed
  ui/stats/                    # analytics: books read, pages, time, streaks, per-month chart
  ui/components/               # RatingStars, formatDuration, formatDateTime
  data/                        # Room entities (Book, ReadingSession, Memo), DAOs, DB, repository
  network/                     # Open Library service + DTOs
```

## Build / test

- Build: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Instrumented tests (device/emulator): `./gradlew connectedDebugAndroidTest`

## Conventions

- No DI framework. Wire dependencies manually in `MainActivity` via a lazy
  `AppContainer`/repository. Add DI only if the app grows a second source.
- State: `ViewModel` + `StateFlow` + `collectAsStateWithLifecycle`.
- New screens follow the existing single-Activity pattern: add a route to the
  NavHost, a `@Composable` screen, keep navigation state minimal.
- Dependencies are declared ONLY in `gradle/libs.versions.toml` (versions +
  libraries + plugins), never hard-coded in build files.
- `minSdk 30`, `targetSdk 37`.

## Never touch

- `gradle/wrapper/*`, `gradlew*`, `gradle.properties` (unless asked)
- Build caches: `build/`, `.gradle/`, `.kotlin/`, `.idea/`
- `local.properties` (machine-specific SDK path)

## Recurring patterns (see .opencode/skills/android-patterns)

- Adding a Room entity/DAO/database
- Adding a Retrofit API call + kotlinx-serialization DTO
- Adding a Compose screen + nav route
