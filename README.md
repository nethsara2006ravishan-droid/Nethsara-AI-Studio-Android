# Nethsara AI Studio (Version 1.0)

**Nethsara AI Studio** is a mobile-first, native Android AI App Development Studio built with **Kotlin** and **Jetpack Compose (Material 3)**. It combines a Gemini-powered multi-file app generator, a mobile code editor, a local Room project workspace with ZIP import/export, a sandboxed WebView live preview, an AI diff-based code fixer, real GitHub repository integration, and an automated Android APK Builder powered by GitHub Actions.

---

## Key Features

- **Main Dashboard**: Hero studio overview, live Gemini/GitHub status pills, project & file metrics, 1-tap module shortcuts, recent projects carousel, and persistent activity history.
- **AI App Creator (Gemini API)**:
  - Natural language multi-file project generation (`HTML/CSS/JS`, `Android Kotlin/Compose`, or `Multi-Stack`).
  - Model selector (`gemini-3.8-flash` (default), `gemini-3.5-flash`, `gemini-3.5-flash-lite`, and `gemini-3.1-flash-lite`).
  - Incremental modification mode (updates only relevant files and preserves unrelated files, with automatic backup).
  - Single-file regeneration.
- **Built-in Mobile Code Editor**:
  - Multi-tab editing with unsaved dot indicator (`●`).
  - Live syntax highlighting (`JetBrains Mono`) for Kotlin, HTML, CSS, JS, JSON, XML, YAML, and Gradle.
  - Line numbers gutter, Find & Replace, Undo/Redo, code formatting, and quick mobile symbol bar (`{ } ( ) < > = ; " / TAB`).
- **Project File Manager**:
  - Persistent local SQLite storage via **Room Database**.
  - Create projects, folders, and files; rename/move/delete entries.
  - Import & Export `.zip` archives safely via Android SAF (`OpenDocument` / `CreateDocument`), automatically excluding `.env` and keystore secrets.
- **Sandboxed Live Preview**:
  - Isolated Android `WebView` with local file/content access disabled and no credential bridges.
  - Mobile vs. Desktop viewport toggle, Fullscreen mode, Refresh, and Runtime JavaScript Error Console.
- **AI Code Fixer**:
  - Analyzes a selected file and pasted error/goal with Gemini.
  - Displays root cause explanation and a color-coded **Before & After Line Diff**.
  - Accept (creates automatic project backup first) or Reject changes.
- **GitHub Integration**:
  - Authenticate via **GitHub OAuth Device Flow** (using a GitHub OAuth App Client ID) or a **Personal Access Token (PAT)** encrypted on-device with Android Keystore AES-256-GCM.
  - Browse/search repositories, create new repositories, import repositories into local workspace, push atomic multi-file commits via Git Data API, download ZIP archives, and view commit history.
- **Android APK Builder (GitHub Actions)**:
  - Does **not** require a Gemini API key.
  - Validates Android Gradle structure (`settings.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, Kotlin/Java sources, `.github/workflows/android-apk.yml`).
  - Injects or exports the included `.github/workflows/android-apk.yml` template.
  - Pushes code to GitHub, triggers `workflow_dispatch`, polls real workflow runs/jobs/steps, and downloads the compiled `.apk` artifact ZIP on success.

---

## Security & Backend Notes

- **API Keys & Tokens**: Stored encrypted on-device using `AndroidKeyStore` (`AES/GCM/NoPadding`) in `SecretVault.kt`. Never hardcoded, logged, bundled in generated files, or included in ZIP exports/GitHub pushes.
- **GitHub OAuth Backend Requirement**: Standard Web OAuth (`Authorization Code` grant) requires a server-side token exchange endpoint so the OAuth `client_secret` is never embedded in the APK. For serverless mobile authentication, use **GitHub OAuth Device Flow** or a **Personal Access Token** directly in the GitHub tab.
- **Cloud APK Builds**: Android APK compilation runs on GitHub Actions `ubuntu-latest` runners. The workflow uses the project Gradle wrapper when its JAR is present; if a text-only ZIP import omitted that binary JAR, it downloads the Gradle distribution specified in `gradle-wrapper.properties`. The starter Android template uses the Gradle 8.9 fallback.

---

## Project Structure

- `app/src/main/java/com/example/MainActivity.kt` — Adaptive navigation shell (`NavigationBar` / `NavigationRail` / Drawer)
- `app/src/main/java/com/example/data/local/` — Room entities, DAO, database, and starter templates (`NeonPulse Music` & `GreenTask Android`)
- `app/src/main/java/com/example/data/security/` — Android Keystore `SecretVault` & DataStore `StudioPreferences`
- `app/src/main/java/com/example/data/network/` — `GeminiApiService` & `GitHubApiService`
- `app/src/main/java/com/example/data/util/` — `ZipManager`, `AndroidProjectValidator`, `CodeUtils`
- `app/src/main/java/com/example/ui/screens/` — All 9 studio module screens
- `.github/workflows/android-apk.yml` — GitHub Actions workflow for building Debug APKs


## Gemini model selection

The app's curated text/code model choices are:
- `gemini-3.8-flash` — default general-purpose model.
- `gemini-3.5-flash` — higher-capability general-purpose alternative.
- `gemini-3.5-flash-lite` — faster, lighter option.
- `gemini-3.1-flash-lite` — lighter stable option.

Image, audio/live, music-generation, research-agent, and computer-use model IDs shown in some model catalogs are intentionally excluded from the text/code generation selector because they are specialized models rather than the app's general `generateContent` use case. The model list is curated, not a live availability guarantee; actual access depends on the Gemini API key, project, region, and current API availability.
