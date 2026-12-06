# CineJoy

**CineJoy** is a lightweight, bring-your-own-sources streaming player for Android, built in native Kotlin with classic Views/XML (no Compose, no Flutter). One APK runs on **phones, Android TV, and desktop mode** (Chromebooks / DeX-style environments).

> ⚠️ **Important:** CineJoy ships with no content. It does not include, host, or bypass any third-party access controls or DRM. You add your own HLS / DASH / MP4 URLs — **only add sources you have the right to use.**

## Features

- **Source list** — add sources by name + URL, tap to play, long-press to remove
- **Adjustable disk cache** — Off / 256 MB / 512 MB / 1 GB / 2 GB / 3 GB / 4 GB / 6 GB (LRU eviction)
- **Adjustable buffer ahead** — 0 to 120 minutes (0 / 2 / 5 / 10 / 15 / 30 / 45 / 60 / 90 / 120)
- **Format support** — HLS (`.m3u8`), DASH (`.mpd`), and progressive streams (MP4 & friends)
- **Media3 / ExoPlayer 1.8.0** playback engine with picture-in-picture on Android 8+
- **TV UI** — Leanback launcher entry, full D-pad navigation: arrows move focus, **OK/Enter selects and plays**, hold OK (or Menu) to delete
- **Windows desktop app** — a self-contained `CineJoy.exe` (bundled Java runtime) playing the same sources via libVLC
- **Mobile "Aether" dark theme** — `#E50914` accent on near-black surfaces
- **Single APK** — minSdk 21, targetSdk 35, works from Android 5.x upward

## Build from source

Requirements: **JDK 17+** and the Android SDK (the Windows exe build additionally needs `jpackage`, which ships with the JDK). No Gradle install is needed — the wrapper downloads its pinned Gradle 9.1.0 distribution on first use.

1. Point the build at the SDK — either set an env var:

   ```powershell
   $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
   ```

   …or create a `local.properties` file at the project root containing:

   ```properties
   sdk.dir=C\:\\Users\\odhia\\AppData\\Local\\Android\\Sdk
   ```

2. Build with the wrapper, from the project root:

   ```powershell
   .\gradlew.bat assembleDebug
   ```

   (First run downloads the Gradle 9.1.0 `-bin` distribution, ~130 MB. If you already have a Gradle install or a cached distribution, calling `gradle assembleDebug` directly works too.)

> [!NOTE]
> The first build downloads Media3 (~20 MB); every other dependency is already in the local Gradle cache.

## Install

```powershell
adb install app\build\outputs\apk\debug\app-debug.apk
```

(Or use the `android install` CLI.) The APK is debug-signed.

## Usage

**Phone / desktop:**
- **Add a source** — tap "Add source", enter a name and URL (if the scheme is missing, `http://` is prepended automatically)
- **Play** — tap a card
- **Remove** — long-press a card, confirm
- **Settings** — gear icon in the header: Cache size, Buffer ahead, Clear cache now

**TV:**
- Launch from the **Leanback launcher row**
- **D-pad** to move focus — focused cards scale up with a purple glow
- **OK / Enter** to play; long-press (or menu button) on a focused card to delete
- **Settings** button in the top header row

## Architecture

Two Gradle modules, package `dev.justin.cinejoy`, six small layers:

| Module / Layer | Location | What it does |
|---|---|---|
| **:app → data** | `data/` | `SourceRepository` (sources in SharedPreferences as JSON via `org.json`) and `SettingsRepository` (cache size in bytes, buffer minutes) |
| **:app → domain** | `domain/` | `StreamType` classification (HLS / DASH / progressive) and format helper utilities |
| **:app → player** | `player/` | `PlayerActivity` on Media3: `SimpleCache` + LRU evictor in `cacheDir/media`, `DefaultLoadControl` buffer tuning, cache-bypass when cache = Off |
| **:app → mobile UI** | `MainActivity.kt` | Source list (RecyclerView), add-source dialog, empty state, dark Aether theme |
| **:app → TV UI** | `tv/` | `TvMainActivity` flat grid, D-pad focus scale + glow, shared settings entry |
| **:app → settings** | `settings/` | Cache size / buffer radio dialogs, clear-cache row — all D-pad focusable |
| **:desktop** | `desktop/` | Java 17 Swing app (`Main`, `PlayerWindow`, `SourceStore`, `SettingsStore`) playing via vlcj/libVLC; packaged into `CineJoy.exe` by `jpackage` |

Components registered in the manifest: `MainActivity` (LAUNCHER), `tv.TvMainActivity` (LEANBACK_LAUNCHER), `player.PlayerActivity` (PiP, singleTop), `settings.SettingsActivity`.

## Startup speed

First-frame time is dominated by your source's host — CineJoy adds almost none of its own:

- **CineJoy's own startup overhead** depends on the "Buffer ahead" setting: at the default **15 min** it's ~1.5 s of buffering before playback starts (`bufferForPlaybackMs = 1500`); setting **Off** drops it to ~0.25 s. The disk cache adds no startup cost (it is bypassed on error and read-hits are local).
- **Reference measurement of cinejoy.pk** (measured in a real browser session, Dec 2026): home page load ~2.6–3.6 s; title page → player page ~1 s; **Play-click → first frame ~5 s on a fresh title (~2 s warm)** on its default "Light" server.
- Raising "Buffer ahead" trades startup speed for resilience: each minute of buffer is in-memory, so 30+ min settings start slower and need RAM headroom.

## Windows desktop app (exe)

The `:desktop` module builds a self-contained Windows app — `CineJoy.exe` with a bundled Java runtime, no Java install needed on the target machine.

**Build locally:**

```powershell
.\gradlew.bat :desktop:zipExe
```

Output: `desktop/build/distrib/CineJoy-windows-x64.zip` — unzip anywhere and run `CineJoy\CineJoy.exe`.

**Playback engine:** [vlcj](https://capricasoftware.co.uk/projects/vlcj) wrapping native **libVLC**. VLC Media Player must be installed on the machine (`CineJoy.exe` detects it; if missing it shows a download link). libVLC plays HLS, MP4/MKV and most codecs; DASH support is partial — prefer HLS/MP4 sources on desktop.

**Data:** sources live in `%APPDATA%\CineJoy\sources.json` using the same JSON shape as the Android app (`id`/`name`/`url`) — you can copy the file between your phone and PC. Settings (`networkCachingSeconds`, 0–120) live in `settings.json` next to it; this maps to libVLC's `--network-caching` and plays the same role as the Android "Buffer ahead" setting.

## CI / Releases (GitHub Actions)

[.github/workflows/build.yml](.github/workflows/build.yml) runs on every push/PR to `main`, on `v*` tags, and on manual `workflow_dispatch`:

- **android** job (Ubuntu): builds debug + release APKs, uploads them as workflow artifacts (incl. the R8 `mapping.txt` for de-obfuscation)
- **desktop** job (Windows): builds the `CineJoy-windows-x64.zip` app image, uploads it as an artifact
- **release** job (tags only): after both builds succeed, attaches both APKs + `mapping.txt` + the Windows zip to a GitHub Release with auto-generated notes

**Cutting a release:** push a tag starting with `v` (e.g. `v1.0.0`) — both jobs attach their outputs (both APKs + the Windows zip) to a GitHub Release with auto-generated notes:

```bash
git tag v1.0.0
git push origin main --tags
```

## Troubleshooting

- **Cache size changes apply on your next playback launch** — the cache singleton is rebuilt with the new size the next time a player screen opens; no app restart needed. "Clear cache" releases the cache safely before deleting.
- **Buffer ahead > 30 min needs RAM headroom** — the buffer is in-memory; the cache is on-disk. On low-RAM devices prefer smaller buffers.
- **A source 404s?** Some hosts serve HLS with odd `Content-Type` headers (e.g. image types) — CineJoy classifies by URL extension, but if a URL is dead, try another.
- **DASH on old TV boxes** — Android 5–6 devices are supported (minSdk 21), but DASH playback there depends on the device's Media3 decoders. HLS or MP4 sources are safer on old hardware.

## License / note

For personal use. CineJoy is an independent project and is **not affiliated with any streaming service**. You are responsible for the sources you add.
