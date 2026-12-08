package com.example.data.local

object StarterTemplates {

    const val ANDROID_APK_WORKFLOW_PATH = ".github/workflows/android-apk.yml"

    val ANDROID_APK_WORKFLOW_YAML = """
name: Build Android Debug APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

permissions:
  contents: read

jobs:
  build-apk:
    name: Build APK with Gradle
    runs-on: ubuntu-latest

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Setup Android SDK
        uses: android-actions/setup-android@v3
        with:
          packages: |
            platforms;android-36
            build-tools;36.0.0
            platforms;android-35
            build-tools;35.0.0

      # Gradle 8.9 supports the lightweight starter template.
      # Projects with a wrapper use their own wrapper version below.
      - name: Setup Gradle fallback
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'

      - name: Build Debug APK
        shell: bash
        run: |
          set -euo pipefail

          if [[ -f "./gradlew" && -f "./gradle/wrapper/gradle-wrapper.jar" ]]; then
            chmod +x ./gradlew
            ./gradlew assembleDebug --stacktrace

          elif [[ -f "./gradle/wrapper/gradle-wrapper.properties" ]]; then
            echo "Gradle wrapper JAR is missing (often omitted from text-only ZIP imports)."
            echo "Downloading the exact Gradle version declared by gradle-wrapper.properties."

            DIST_URL="${'$'}(sed -n 's/^distributionUrl=//p' gradle/wrapper/gradle-wrapper.properties | sed 's/\\:/\:/g')"
            if [[ -z "${'$'}DIST_URL" ]]; then
              echo "Could not read distributionUrl from gradle-wrapper.properties."
              exit 1
            fi

            DIST_FILE="${'$'}RUNNER_TEMP/gradle-distribution.zip"
            curl --fail --location --silent --show-error "${'$'}DIST_URL" --output "${'$'}DIST_FILE"
            unzip -q "${'$'}DIST_FILE" -d "${'$'}RUNNER_TEMP"

            DIST_NAME="${'$'}(basename "${'$'}DIST_URL" .zip)"
            GRADLE_HOME="${'$'}RUNNER_TEMP/${'$'}DIST_NAME"
            "${'$'}GRADLE_HOME/bin/gradle" assembleDebug --stacktrace

          else
            echo "No Gradle wrapper found. Using the installed Gradle 8.9 fallback."
            gradle assembleDebug --stacktrace
          fi

      - name: Upload Debug APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: app-debug-apk
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
          retention-days: 14
""".trimIndent()

    fun createStarterMusicPlayerFiles(projectId: Long): List<ProjectFileEntity> {
        val indexHtml = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>NeonPulse Player</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
  <div class="app">
    <header class="topbar">
      <div class="brand">
        <span class="dot"></span>
        <span>NeonPulse</span>
      </div>
      <span class="badge">LIVE PREVIEW</span>
    </header>

    <section class="now-playing">
      <div class="cover">
        <div class="wave"></div>
      </div>
      <h1 id="trackTitle">Emerald Horizon</h1>
      <p id="trackArtist">Nethsara Synthwaves</p>

      <div class="progress-wrap">
        <input id="seekBar" type="range" min="0" max="100" value="28" />
        <div class="times">
          <span id="currentTime">0:54</span>
          <span id="totalTime">3:12</span>
        </div>
      </div>

      <div class="controls">
        <button id="prevBtn" aria-label="Previous">&#9664;&#9664;</button>
        <button id="playBtn" class="play-btn" aria-label="Play/Pause">&#9654;</button>
        <button id="nextBtn" aria-label="Next">&#9654;&#9654;</button>
      </div>
    </section>

    <section class="playlist">
      <h2>Emerald Focus Playlist</h2>
      <ul id="trackList"></ul>
    </section>
  </div>
  <script src="app.js"></script>
</body>
</html>
""".trimIndent()

        val stylesCss = """
:root {
  --bg: #070b09;
  --card: #101915;
  --emerald: #10b981;
  --neon: #39ff88;
  --text: #f3faf6;
  --muted: #8ca698;
}
* { box-sizing: border-box; margin: 0; padding: 0; }
body {
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  background: radial-gradient(circle at top right, #0d3b23, var(--bg) 55%);
  color: var(--text);
  min-height: 100vh;
  padding: 18px;
}
.app { max-width: 440px; margin: 0 auto; display: flex; flex-direction: column; gap: 16px; }
.topbar { display: flex; justify-content: space-between; align-items: center; }
.brand { display: flex; align-items: center; gap: 8px; font-weight: 700; font-size: 18px; }
.dot { width: 10px; height: 10px; border-radius: 50%; background: var(--neon); box-shadow: 0 0 12px var(--neon); }
.badge { font-size: 11px; padding: 4px 10px; border-radius: 999px; background: rgba(57,255,136,0.12); color: var(--neon); border: 1px solid rgba(57,255,136,0.35); }
.now-playing {
  background: var(--card); border: 1px solid #1e3328; border-radius: 20px; padding: 20px; text-align: center;
}
.cover {
  width: 120px; height: 120px; margin: 0 auto 14px; border-radius: 24px;
  background: linear-gradient(135deg, #0c4024, #10b981); display: grid; place-items: center;
  box-shadow: 0 12px 30px rgba(16,185,129,0.22);
}
.wave { width: 48px; height: 48px; border-radius: 50%; border: 3px solid var(--neon); }
h1 { font-size: 20px; margin-bottom: 4px; }
p { color: var(--muted); font-size: 13px; margin-bottom: 16px; }
.progress-wrap input { width: 100%; accent-color: var(--neon); }
.times { display: flex; justify-content: space-between; font-size: 11px; color: var(--muted); margin-top: 4px; }
.controls { display: flex; justify-content: center; align-items: center; gap: 18px; margin-top: 16px; }
.controls button {
  background: #17271f; color: var(--text); border: 1px solid #264033;
  width: 44px; height: 44px; border-radius: 50%; cursor: pointer; font-size: 14px;
}
.controls .play-btn {
  width: 56px; height: 56px; background: var(--neon); color: #04120a; font-weight: 700; border: none; font-size: 18px;
}
.playlist { background: var(--card); border: 1px solid #1e3328; border-radius: 20px; padding: 16px; }
.playlist h2 { font-size: 14px; color: var(--emerald); margin-bottom: 10px; text-transform: uppercase; letter-spacing: 0.06em; }
.playlist ul { list-style: none; display: flex; flex-direction: column; gap: 8px; }
.playlist li {
  display: flex; justify-content: space-between; align-items: center; padding: 10px 12px;
  border-radius: 12px; background: #13201a; cursor: pointer; font-size: 14px;
}
.playlist li.active { border: 1px solid var(--neon); background: #143223; color: var(--neon); }
""".trimIndent()

        val appJs = """
const tracks = [
  { title: "Emerald Horizon", artist: "Nethsara Synthwaves", duration: 192 },
  { title: "Midnight Compiler", artist: "Kotlin Flow", duration: 215 },
  { title: "Neon Matrix Drive", artist: "Studio 808", duration: 174 },
  { title: "Cyber Garden", artist: "Deep Forest", duration: 240 }
];

let currentIndex = 0;
let isPlaying = false;
let elapsed = 54;
let timer = null;

const titleEl = document.getElementById("trackTitle");
const artistEl = document.getElementById("trackArtist");
const seekBar = document.getElementById("seekBar");
const currentTimeEl = document.getElementById("currentTime");
const totalTimeEl = document.getElementById("totalTime");
const playBtn = document.getElementById("playBtn");
const trackList = document.getElementById("trackList");

function fmt(sec) {
  const m = Math.floor(sec / 60);
  const s = Math.floor(sec % 60).toString().padStart(2, "0");
  return `${'$'}{m}:${'$'}{s}`;
}

function render() {
  const t = tracks[currentIndex];
  titleEl.textContent = t.title;
  artistEl.textContent = t.artist;
  totalTimeEl.textContent = fmt(t.duration);
  currentTimeEl.textContent = fmt(elapsed);
  seekBar.value = Math.round((elapsed / t.duration) * 100);
  playBtn.innerHTML = isPlaying ? "&#10074;&#10074;" : "&#9654;";

  trackList.innerHTML = "";
  tracks.forEach((item, idx) => {
    const li = document.createElement("li");
    li.className = idx === currentIndex ? "active" : "";
    li.innerHTML = `<span>${'$'}{item.title}</span><span>${'$'}{fmt(item.duration)}</span>`;
    li.onclick = () => { currentIndex = idx; elapsed = 0; isPlaying = true; startTimer(); render(); };
    trackList.appendChild(li);
  });
}

function startTimer() {
  clearInterval(timer);
  if (isPlaying) {
    timer = setInterval(() => {
      elapsed++;
      if (elapsed >= tracks[currentIndex].duration) {
        currentIndex = (currentIndex + 1) % tracks.length;
        elapsed = 0;
      }
      render();
    }, 1000);
  }
}

playBtn.onclick = () => { isPlaying = !isPlaying; startTimer(); render(); };
document.getElementById("prevBtn").onclick = () => {
  currentIndex = (currentIndex - 1 + tracks.length) % tracks.length;
  elapsed = 0; render();
};
document.getElementById("nextBtn").onclick = () => {
  currentIndex = (currentIndex + 1) % tracks.length;
  elapsed = 0; render();
};
seekBar.oninput = (e) => {
  elapsed = Math.floor((e.target.value / 100) * tracks[currentIndex].duration);
  render();
};

render();
""".trimIndent()

        return listOf(
            ProjectFileEntity(projectId = projectId, path = "index.html", content = indexHtml),
            ProjectFileEntity(projectId = projectId, path = "styles.css", content = stylesCss),
            ProjectFileEntity(projectId = projectId, path = "app.js", content = appJs),
            ProjectFileEntity(
                projectId = projectId,
                path = "README.md",
                content = "# NeonPulse Music Player\n\nStarter HTML/CSS/JS web app built inside Nethsara AI Studio."
            )
        )
    }

    fun createStarterAndroidFiles(projectId: Long): List<ProjectFileEntity> {
        val settingsGradle = """
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "GreenTask"
include(":app")
""".trimIndent()

        val rootBuildGradle = """
plugins {
    id("com.android.application") version "8.7.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
""".trimIndent()

        val gradleProperties = """
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
""".trimIndent()

        val appBuildGradle = """
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.nethsara.greentask"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nethsara.greentask"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.00"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.15.0")
}
""".trimIndent()

        val manifestXml = """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
""".trimIndent()

        val stringsXml = """
<resources>
    <string name="app_name">GreenTask</string>
</resources>
""".trimIndent()

        val mainActivityKt = """
package com.nethsara.greentask

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF39FF88),
                    background = Color(0xFF070B09),
                    surface = Color(0xFF101915)
                )
            ) {
                GreenTaskApp()
            }
        }
    }
}

@Composable
fun GreenTaskApp() {
    var taskInput by remember { mutableStateOf("") }
    val tasks = remember { mutableStateListOf("Design Emerald UI", "Push to GitHub", "Build APK via Actions") }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("GreenTask Studio App", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = taskInput,
                    onValueChange = { taskInput = it },
                    label = { Text("New task") },
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (taskInput.isNotBlank()) {
                        tasks.add(0, taskInput.trim())
                        taskInput = ""
                    }
                }) {
                    Text("Add")
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tasks) { task ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(task, modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}
""".trimIndent()

        val readme = """
# GreenTask Android Template

A minimal Jetpack Compose Android project pre-configured with `.github/workflows/android-apk.yml` for automated Debug APK builds on GitHub Actions.
""".trimIndent()

        return listOf(
            ProjectFileEntity(projectId = projectId, path = "settings.gradle.kts", content = settingsGradle),
            ProjectFileEntity(projectId = projectId, path = "build.gradle.kts", content = rootBuildGradle),
            ProjectFileEntity(projectId = projectId, path = "gradle.properties", content = gradleProperties),
            ProjectFileEntity(projectId = projectId, path = "app/build.gradle.kts", content = appBuildGradle),
            ProjectFileEntity(projectId = projectId, path = "app/src/main/AndroidManifest.xml", content = manifestXml),
            ProjectFileEntity(projectId = projectId, path = "app/src/main/res/values/strings.xml", content = stringsXml),
            ProjectFileEntity(projectId = projectId, path = "app/src/main/java/com/nethsara/greentask/MainActivity.kt", content = mainActivityKt),
            ProjectFileEntity(projectId = projectId, path = ANDROID_APK_WORKFLOW_PATH, content = ANDROID_APK_WORKFLOW_YAML),
            ProjectFileEntity(projectId = projectId, path = "README.md", content = readme)
        )
    }
}
