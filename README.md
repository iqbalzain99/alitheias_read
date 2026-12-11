# Alitheia's Read

A quiet, local-first bookshelf for Android: track what you read, finish it, and
keep the notes.

## What it does

- **Library** — realistic covers on a shelf, continue-reading strip, sort by
  recent/title/author/progress, filters for status, favorites, tags.
- **Add books** — Open Library search (title/author/ISBN), manual entry, import
  a TXT/PDF file from device storage, Goodreads CSV import.
- **Reader** — paged TXT with page indicator, PDF pager with page slider,
  position saved per book. Public-domain scans stream from archive.org and are
  cached; lending-restricted editions are labelled and never offered as
  readable.
- **Tracking** — status (want/reading/finished/DNF), rating, review, notes,
  tags, progress, reading log, memos.
- **Timer** — survives rotation and process death, saves sessions with pages.
- **Timeline & Stats** — streak, month calendar, reading heat, yearly goal,
  Yearly Wrap.
- **Data** — CSV export/import, full JSON backup/restore (atomic), metadata
  refresh.

## Build

```bash
./gradlew assembleDebug            # debug APK
./gradlew testDebugUnitTest        # unit tests
./gradlew connectedDebugAndroidTest  # instrumented tests (device)
```

Kotlin 2.2.10 · Compose BOM 2025.12.00 · Room 5 · minSdk 30 · targetSdk 37.

## Release build

Release signing reads `keystore.properties` from the repo root (never
committed):

```properties
storeFile=keystore/alitheias-read.jks
storePassword=...
keyAlias=alitheias
keyPassword=...
```

Without that file the release variant builds unsigned. With it:

```bash
./gradlew assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

R8 and resource shrinking are enabled for release; rules live in
`app/proguard-rules.pro`. Keep the keystore and its passwords safe: losing them
means you can never update an installed copy of the app.

## Project layout

```
app/src/main/java/com/miz/alitheiasread/
  ui/library/    shelf, filters, add/import
  ui/detail/     status, rating, notes, tags, log, memos
  ui/reader/     paged TXT + PDF readers
  ui/timer/      reading session timer
  ui/timeline/   streak + calendar + log feed
  ui/stats/      analytics + reading goal
  ui/wrap/       Yearly Wrap
  ui/settings/   theme, goal, CSV/JSON, about
  data/          Room entities, DAOs, repository, stats helpers
  network/       Open Library client
```

## Data safety

Room schema is at **v5** with migrations from v1. JSON backup is the supported
way to move a library between installs; restore replaces all current data in a
single transaction.
