# CineJoy — Shared Build Contract (ALL agents MUST follow exactly)

Native Kotlin Android app. NO Flutter, NO Compose, NO Material/ConstraintLayout libraries (not cached).
Classic Views + AppCompat only. Kotlin 2.4.20, AGP 8.13.1, Gradle 9.1.0, minSdk 21, compileSdk 36, targetSdk 35.

## Package / module
- namespace + package root: `dev.justin.cinejoy`
- single Gradle module `:app`

## File ownership (NEVER touch files owned by another agent)
- resources agent: `app/src/main/res/**` (values, drawables, mipmaps)
- core agent: `app/src/main/java/dev/justin/cinejoy/data/**` and `.../domain/**`
- player agent: `app/src/main/java/dev/justin/cinejoy/player/**` + `res/layout/activity_player.xml`
- mobile agent: `app/src/main/java/dev/justin/cinejoy/MainActivity.kt` (+ any files in that package except data/domain/player/settings/tv) + `res/layout/activity_main.xml`, `res/layout/item_source.xml`, `res/layout/dialog_add_source.xml`
- settings agent: `app/src/main/java/dev/justin/cinejoy/settings/**` + `res/layout/activity_settings.xml`
- tv agent: `app/src/main/java/dev/justin/cinejoy/tv/**` + `res/layout/activity_tv_main.xml`, `res/layout/item_source_tv.xml`

## Resource names (created by resources agent — reference, don't create)
- Colors: `accent` #E50914, `bg` #000000, `surface` #141414, `surfaceHigh` #1F1F23,
  `textPrimary` #F5F5F1, `textSecondary` #B3B3B3, `divider` #262626,
  `tvBg` #0B0C10, `tvSurface` #151720, `tvSurfaceHigh` #1F2330, `tvAccent` #7C5CFF,
  `tvAccentHi` #9D85FF, `tvText` #F2F3F7, `tvTextDim` #9AA0B0
- Themes: `Theme.CineJoy` (parent `Theme.AppCompat.NoActionBar`, windowBackground @color/bg),
  `Theme.CineJoy.Tv` (same parent, windowBackground @color/tvBg)
- Strings: `app_name` = "CineJoy"
- Dimens: `card_radius` = 10dp, `space_md` = 12dp, `space_lg` = 16dp, `space_xl` = 24dp

## Data layer APIs (core agent implements EXACTLY these signatures)
```kotlin
package dev.justin.cinejoy.data

data class Source(val id: String, val name: String, val url: String, val addedAt: Long)

object SourceRepository {
    fun load(ctx: Context): List<Source>
    fun save(ctx: Context, sources: List<Source>)
    fun add(ctx: Context, name: String, url: String): Source   // id = UUID
    fun remove(ctx: Context, id: String)
}
```
Storage: SharedPreferences file "cinejoy_sources", JSON array via org.json (built into Android, zero deps).

```kotlin
package dev.justin.cinejoy.data

object SettingsRepository {
    // Cache size in bytes, range 0..6_442_450_944 (6 GiB), default 2_147_483_648 (2 GiB)
    fun cacheSizeBytes(ctx: Context): Long
    fun setCacheSizeBytes(ctx: Context, bytes: Long)
    // Buffer ahead in minutes, range 0..120 (2 hrs), default 15
    fun bufferMinutes(ctx: Context): Int
    fun setBufferMinutes(ctx: Context, minutes: Int)
}
```
Storage: SharedPreferences file "cinejoy_settings".

## Player entry point (player agent implements; everyone else calls)
```kotlin
package dev.justin.cinejoy.player

class PlayerActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_TITLE = "extra_title"
        fun start(ctx: Context, title: String, url: String)  // startActivity helper
    }
}
```

## Player implementation requirements (player agent)
- Media3 1.8.0: `androidx.media3:media3-exoplayer`, `media3-ui`, `media3-exoplayer-hls`, `media3-exoplayer-dash`, `media3-datasource` (already in app/build.gradle.kts — do NOT edit build files)
- `SimpleCache` in `File(ctx.cacheDir, "media")` + `LeastRecentlyUsedCacheEvictor(cacheSizeBytes)`; if cacheSizeBytes == 0 → bypass cache entirely (direct DataSource)
- `DefaultLoadControl.Builder().setBufferDurationsMs(minBufferMs, maxBufferMs, bufferForPlaybackMs, bufferForPlaybackAfterRebufferMs)` from `bufferMinutes`: minutes*60_000 clamped so minBufferMs >= bufferForPlaybackMs and maxBufferMs >= minBufferMs; 0 minutes → minimal (500/1000/250/250)
- Media source by URI: `.m3u8` → HlsMediaSource, `.mpd` → DashMediaSource, else ProgressiveMediaSource; all through CacheDataSource.Factory (FLAG_IGNORE_CACHE_ON_ERROR)
- `PlayerView` fullscreen, keepScreenOn, player controls, handle audio focus, release in onDestroy/onStop
- Custom cache/buffer must be rebuilt when settings change (read settings in onCreate)

## Mobile UI requirements (mobile agent)
- MainActivity: dark theme (Theme.CineJoy), toolbar-style header with "CineJoy" wordmark (textPrimary, bold, letterSpacing -0.3), settings gear icon top-right → SettingsActivity
- RecyclerView list of sources: card items (surface bg, card_radius corners, divider hairline), title textPrimary, URL textSecondary small, tap → PlayerActivity.start, long-press → confirm delete
- FAB or bottom button "Add source" → dialog_add_source (name + URL EditTexts, accent positive button)
- Empty state: centered "Add your first source" textSecondary
- D-pad focusable rows (android:focusable, focus highlight via foreground ripple/drawable) so it also works on desktop mode

## TV UI requirements (tv agent)
- TvMainActivity: Theme.CineJoy.Tv, landscape, flat layout: top nav row (wordmark "CINEJOY" bold + Settings button), then grid/list of source cards
- Cards: tvSurface bg, card_radius, title tvText, url tvTextDim; focused state MUST scale 1.06x with 3dp tvAccentHi border + glow (use a focus-change listener setting scale/border drawable — no blur)
- D-pad navigation must work out of the box (focusable card views, nextFocus hints not required)
- Long-press (or menu button) on focused card → delete confirm; OK/Enter → PlayerActivity.start
- Settings button → SettingsActivity (shared, must be D-pad usable)

## Settings UI requirements (settings agent)
- SettingsActivity: Theme.CineJoy, list-style rows:
  - "Cache size" row: shows current value ("2 GB"); opens dialog with radio choices [Off, 256 MB, 512 MB, 1 GB, 2 GB, 3 GB, 4 GB, 6 GB] → SettingsRepository.setCacheSizeBytes (Off = 0)
  - "Buffer ahead" row: shows current ("15 min"); radio choices [Off, 2, 5, 10, 15, 30, 45, 60, 90, 120 min] with descriptions (<=5 "Fast start, lower memory", <=30 "Resilient, smooth seeking", >30 "Deep buffer (long stream caching)")
  - "Clear cache" row: wipes SimpleCache dir `File(ctx.cacheDir, "media")` recursively, shows freed MB
  - All controls D-pad focusable (works on TV too)
- Live-update: after change, player picks it up next launch (no broadcast needed)

## Hard rules for every agent
- Kotlin only, classic Views/XML layouts, AppCompat, org.json for JSON, no new Gradle deps, no Compose/Flutter/Material/ConstraintLayout
- No network calls except playing user-provided URLs
- Reference only resource names listed above; if you need another string, add it in YOUR OWN layout via android:text hardcode is NOT allowed for app_name only — other literal strings may be inline in layouts/code
- Code must compile with Kotlin 2.4.20 / compileSdk 36 / minSdk 21 (no APIs above minSdk without runtime check)
