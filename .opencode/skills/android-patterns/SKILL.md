---
name: android-patterns
description: Reference for the recurring Android patterns in Alitheia's Read. Use when adding a Room entity/DAO/database, a Retrofit + kotlinx-serialization API call, or a new Compose screen + navigation route. Read before editing data/, network/, or ui/ so changes copy existing conventions instead of re-deriving them.
---

# Android Patterns (Alitheia's Read)

All code under `app/src/main/java/com/miz/alitheiasread/`. Dependencies are
declared ONLY in `gradle/libs.versions.toml` — never hard-coded in a build
file.

## 1. Room entity + DAO + database

- Entity lives in `data/` (e.g. `Book.kt`) as `@Entity` data class with a
  `@PrimaryKey(autoGenerate = true)` Long `id`.
- DAO in `data/` (`@Dao` interface, `@Insert(onConflict = REPLACE)`,
  `@Query` with `Flow<List<T>>` return for reactive lists).
- `@Database` class in `data/` with `entities = [...]`, `version = 1`,
  `exportSchema = false`; instantiated via
  `Room.databaseBuilder(context, ...).build()` in a lazy singleton.
- Database/DAO are wired into the repository (also in `data/`), which is the
  only thing ViewModels talk to.

## 2. Retrofit + kotlinx-serialization API call

- DTOs: `@Serializable` data classes in `network/`, fields named to match the
  JSON (use `@SerialName` only when they differ).
- Service: `interface` in `network/` with `@GET("...") suspend fun ...`.
- Client: a Retrofit instance with `asConverterFactory(contentType)` from
  `kotlinx.serialization` retrofit converter; base URL `https://gutendex.com/`.
- Exposed to the UI through the repository, never directly from composables.

## 3. Compose screen + nav route

- Screens live in their package: `ui/library/`, `ui/search/`, `ui/detail/`,
  `ui/reader/`.
- Each screen = a `@Composable` function + a `ViewModel` holding a
  `StateFlow<UiState>` collected via `collectAsStateWithLifecycle()`.
- Routes are string constants in `MainActivity.kt`'s `NavHost`; navigation
  arguments stay minimal (usually just a book `id`).
- Tabs use `NavigationSuiteScaffold`; pushed screens use `navigation-compose`.

## Conventions to preserve

- No DI framework; wire dependencies in a lazy `AppContainer` in
  `MainActivity`.
- Theme via `AlitheiasReadTheme { ... }`; Material 3 components only.
- `minSdk 30`, `targetSdk 37`.
