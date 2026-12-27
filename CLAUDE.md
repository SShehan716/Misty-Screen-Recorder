# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

Misty Screen Recorder (lite) is a native Android screen recorder app. It's a two-module Gradle project:

- **`app`** (`com.ss.Misty_Screen_Recoder_lite`) — the actual application: UI, recordings library, video trimming, an encrypted "vault" for hiding videos, and a floating recording-control dock.
- **`hbrecorder`** (`com.hbisoft.hbrecorder`) — a vendored/forked copy of the HBRecorder screen-recording library (originally from `HBiSoft/HBRecorder`, distributed via JitPack). It's included as a local module (`project(path: ':hbrecorder')`), not a remote dependency, so changes to the recording engine itself happen here.

Tests: `app/src/test/.../RecordingSettingsTest.java` covers the settings parsing/mapping helpers, the qualities and their frame sizes, and the custom-quality fallback, `FloatingDockFormatTest` the timer text `PinManagerTest` the PIN lockout and `ReviewPromptTest` when a rating may be asked for; `hbrecorder/src/test` has `FramePacerTest` and `Mp4RotationTest` (`./gradlew testDebugUnitTest`). Everything else is only the default `ExampleUnitTest`/`ExampleInstrumentedTest` placeholders; recording flows are verified by hand on a device/emulator.

This project has a knowledge graph at graphify-out/ with god nodes,
community structure, and cross-file relationships.

Rules:

- For codebase questions, first run `graphify query "<question>"`
  when graphify-out/graph.json exists.
- Use `graphify path "<A>" "<B>"` for relationships and
  `graphify explain "<concept>"` for focused concepts.
- After modifying code, run `graphify update .` to keep the graph current.

## Architecture

### Recording pipeline

- `RecordingController` (`app/`, an app-wide singleton) owns the single `HBRecorder` and implements `HBRecorderListener`. It sets the output file (MediaStore entry on Q+), starts/stops/pauses recording, publishes the finished file to the gallery, deletes the empty entry a failed start leaves, stops the floating dock and updates the Quick Settings tile. Because it isn't tied to an activity, a recording survives `MainActivity` being destroyed (Back, swiped from Recents, reclaimed in the background). **Never stop the recording from an activity lifecycle method.** UI that shows "recording" must ask `hasStarted()`: `isRecording()` is also true while the service starts or shuts down after a failed start.
- `MainActivity` is UI only: runtime permissions (asked at START, never on launch: `beginStart()` → `continueStart()` → `requestScreenCapture()`), the MediaProjection consent dialog (asks for the whole screen on Android 14+, not "one app"; needs an activity; it passes the result to `RecordingController.start()`), the home and recording views (one layout, swapped by `RecordingController` state), the Quality/Sound/Bubble tiles, the four most recent recordings, error dialogs and the overlay-permission prompt. It attaches itself as `RecordingController.Ui` in `onCreate` and detaches in `onDestroy`.
- The home tiles open a `ChoiceSheet` (bottom sheet) and save straight to the **default** `SharedPreferences`: `record_quality`, `audio_enabled` + `saved_audio_source`, `key_floating_dock_enabled`. `CustomQualityActivity` edits the `saved_*` video choices; `CustomQuality` lists only what the device's encoders support. `SettingsActivity` and `CustomQualityActivity` build their rows with `SettingRow`.
- `RecordingSettings` is the single source of truth applied to `HBRecorder` right before every recording (`applyTo()`), for both the in-app button and the tile. `record_quality` is `smooth` (720p, 60 fps), `sharp` (the screen's resolution up to 1440p, or the largest same-shaped frame the encoder takes, 30 fps), `small` (720p, 30 fps) or `custom` (the `saved_*` choices). It always calls `enableCustomSettings()` (otherwise HBRecorder ignores bitrate/fps) and orients width/height to the screen. Note `HBRecorder.setScreenDimensions` takes `(height, width)`. `RecordingSettings.migrate()` (run from `MyApplication`) upgrades old prefs (v2: stale Advanced values; v3: removes the old `ScreenRecorderSettings` prefs and `saved_audio_enabled`; v4: drops saved WebM/VP8/H.263 choices; v5: turns the old Quick/Advanced tab and HD switch into `record_quality`). Frame size follows the screen's aspect ratio, falling back to 16:9 if the encoder can't handle it.
- Actual capture happens inside `hbrecorder`'s `ScreenRecordService` (a foreground service, `foregroundServiceType="mediaProjection|microphone"`) using `MediaProjection` + `MediaRecorder`. On Android 10+ "System audio"/"System + Mic" are captured by `InternalAudioCapture` (AudioPlaybackCapture) and muxed with the video by `AvMuxer` on a background thread after stop; see `AUDIO_SOURCE_GUIDE.md`.
- `FrameRelay` (GL, own thread) sits between the virtual display and `MediaRecorder`'s surface. It drops frames above the chosen frame rate (`FramePacer`; without it the encoder gets every frame the screen draws) and, while the screen is in the other orientation than the video, turns the picture a quarter so it fills the frame. If GL setup fails, recording goes straight to the encoder: no cap, black bars on rotation. At the end `applyBestRotation()` patches the MP4 header (`Mp4Rotation`) so the orientation recorded longest plays upright; `AvMuxer` and `TrimUtils` must keep that rotation with `setOrientationHint`.
- Rotation gotchas: `Display` still reports the old rotation inside `onDisplayChanged`, so `ScreenRecordService` re-checks in `onConfigurationChanged` (and 300 ms later). Detach the virtual display's surface while resizing, or a cropped frame can stay on a still screen. Android mirrors a cropped, shrunken picture while it rotates, so `FrameRelay` keeps the last good frame for 700 ms after a turn (`FramePacer.holdUntil`).
- `ScreenRecordService` also ends and saves the recording itself when the system stops the projection (`MediaProjection.Callback.onStop`) or storage runs low, and records without sound (`HBRecorderOnWarning`) if `RECORD_AUDIO` is missing: starting it with the microphone service type without that permission crashes on Android 14+. If Android refuses the microphone type anyway, `startFgs` retries without it (no sound); if it refuses the capture itself, that is reported as an error. Its notification has Pause/Resume and Stop; pause state reaches `RecordingController` through the recorder callbacks.
- System-audio temp files live in `files/unsaved_recordings` and are only deleted once the final file is written; `RecordingController.recoverUnsaved()` finishes leftovers.
- `Constants` (hbrecorder) defines error codes such as `MAX_FILE_SIZE_REACHED_ERROR` and `SETTINGS_ERROR`. A `SETTINGS_ERROR` makes `RecordingController` ask the attached UI for one retry that records with `RecordingSettings.applySafeDefaults()` (H.264/MP4, 720p, 30 fps, 4 Mbps, mic) without overwriting the user's saved choices. `ScreenRecordService.onStartCommand` reports a single error and stops at the first failed init step (a `MediaRecorder.prepare()` failure is reported as `SETTINGS_ERROR`).

### Floating dock (floating controls)

`FloatingDockService` draws the floating recording controls as overlay windows (`SYSTEM_ALERT_WINDOW`). Collapsed it's a 56dp dark bubble with a pulsing REC dot and live timer that snaps to the nearest edge and, after 3 s idle, tucks half off-screen and fades. A tap opens a pill (pause/resume, stop, hide) towards the middle of the screen; it collapses after 5 s or on a tap outside (`FLAG_WATCH_OUTSIDE_TOUCH`). Dragging shows a separate "Hide" drop target; dropping there stops the service for this recording only. Position (side + relative height) is saved in `dock_on_right` / `dock_y_fraction`. Gotchas: overlay `params.x/y` are relative to the area inside the system bars (`area()`), not the screen (in landscape the nav bar can be on the left); the bubble claims `setSystemGestureExclusionRects` so dragging it from the edge doesn't trigger the Back gesture; don't move the window on touch-down (it drops the drag). The service calls `RecordingController` directly (`pause/resume/stop`, `getElapsedMs`, `isPaused`), no broadcasts.

Whether it appears is the user's "Bubble" choice (`RecordingSettings.isDockEnabled`, pref `key_floating_dock_enabled`), offered on the home screen and in Settings ("Floating bubble"). It applies to in-app recordings only; tile-started ones never show it (`start(..., fromTile)`). `RecordingController.HBRecorderOnStart` calls `showDockIfEnabled()`, and `onDockPreferenceChanged()` applies a change mid-recording (choosing "Show" then does show it, even for a tile recording).

### Quick Settings tile

`RecordTileService` is an *active* tile (`ACTIVE_TILE` meta-data): it doesn't refresh when the shade opens, so state changes must be pushed with `RecordTileService.requestUpdate(context[, recording])`. `RecordingController`'s callbacks and `MyApplication.onCreate` already do this. Tapping it while idle launches `MainActivity` with `ACTION_START_FROM_TILE`. `MainActivity` asks for the microphone if audio is on and it isn't granted (recording silently if refused), shows the system MediaProjection consent dialog, starts recording through the controller, then `moveTaskToBack()`s on start so the user returns to their app. Tile-started recordings never show the floating controls. Tapping while recording calls `RecordingController.stop()`. A persisted "session active" flag (`setSessionActive`) detects a tile left saying "Recording" after the process died mid-recording; the next tap only corrects the tile instead of starting a new recording.

### Recordings library & playback

`RecordingsLoader` queries `MediaStore` for this app's recordings (no `READ_MEDIA_VIDEO`: Google Play limits it to gallery-like apps, so on Android 13+ recordings from a previous install aren't listed); `RecordingsActivity` shows them as a grid and `MainActivity` the latest four, both through `RecordingsAdapter` + `RecordingItem`. Deleting hides the item for 6 s (Undo) and only then removes the file, or at once in `onStop`. `VideoPlayerActivity` plays a recording back using Media3 ExoPlayer with our own `player_controls.xml`; the `exo_styled_controls_*` drawables override Media3's by name, so they look unused but aren't. Trim and Share are hidden for vault videos. `TrimActivity` + `TrimUtils` handle in-app trimming of a recording.

### Vault (hidden/encrypted storage)

- `VaultManager` is a singleton that moves videos out of the public gallery into app-private storage (`vault/` dir + a `vault_index.json` metadata index tracking `originalName`, `encrypted`, `dateAdded`, `sizeBytes` per item), and can restore them back to the gallery. All file I/O runs on a single-thread `ExecutorService`, with callbacks posted back to the main thread via a `Handler`. The index is written with `AtomicFile`, before the gallery original is deleted; vault files missing from the index are listed as `recovered_*`, and copies in progress use a `.partial` suffix.
- `VaultCrypto` optionally encrypts vault files with AES-256-GCM using a non-exportable key from the Android Keystore. Files are encrypted in independent 4MB chunks (format: `MAGIC("MSTYENC1")` + repeated `[ivLen][iv][ciphertextLen][ciphertext+tag]` chunks) so multi-gigabyte videos never need to fit in memory. `VaultCrypto.isEncryptedFile()` sniffs the magic bytes to detect encrypted files.
- `PinManager` gates vault access with a PIN, stored only as a salted PBKDF2-HmacSHA1 hash (never the raw PIN) in `SharedPreferences`, verified with constant-time comparison. Five wrong PINs lock it for 30 s, doubling up to 1 h.
- `VaultActivity` is the UI tying these three together, including the in-screen PIN keypad (unlock, create, repeat, lockout countdown). It sets `FLAG_SECURE`, so screenshots of it are blank; `VideoPlayerActivity` does the same for vault videos. Leaving the app locks it (`lock()` from `onStop`; a playing vault video closes itself and returns `RESULT_LEFT_APP`), and no screen outside the PIN shows what or how much is hidden.

### Asking for a rating

`ReviewPrompt` uses Google's in-app review card. It is requested when the user returns to the home screen after watching one of their own recordings (never a vault video), with at least 3 saved recordings, 3 days since install and 30 days since the last time (or since "Rate this app" was tapped). Play decides whether the card really appears and never reports it. Don't add a question before it or a button that triggers it (Play policy); "Rate this app" in Settings opens the store page. The card only shows for builds installed from Play (e.g. internal testing), not for sideloaded ones.

### Privacy policy

`app/src/main/assets/privacy_policy.html` is the only copy in the repo. `PrivacyPolicyActivity` shows it in a `WebView` (offline, JavaScript off, links open in the browser). Google Play links to https://ssgadgetstore.blogspot.com/p/misty-screen-recorder-privacy-policy.html, so after editing the file, update that page too. Update the policy when permissions, SDKs or data handling change.

### Logging

Use `LogUtils` (not `android.util.Log` directly) for all app-module logging — it's a thin wrapper gated by `BuildConfig.DEBUG` so debug logs are compiled out of release builds. `buildFeatures { buildConfig true }` in `app/build.gradle` exists specifically to support this.

### Signing / release

`app/build.gradle` release build type has `minifyEnabled true` + `shrinkResources true` with ProGuard rules in `app/proguard-rules.pro`; that file currently blanket-keeps both `com.ss.Misty_Screen_Recoder_lite.**` and `com.hbisoft.hbrecorder.**`, so R8 shrinking of app/library code is effectively disabled — only third-party deps get shrunk.
