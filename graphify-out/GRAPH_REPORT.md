# Graph Report - Misty-Screen-Recoder(lite)  (2026-12-24)

## Corpus Check
- 63 files · ~39,116 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 919 nodes · 2038 edges · 51 communities (35 shown, 16 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 154 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `08cc51a5`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotificationReceiver.java
- Trim Utilities & Video Editing
- File Naming & Output Watching
- Recordings Library UI
- Recording Settings & Format Config
- App Init & PIN Security
- Vault Encryption & Storage
- Audio Source Guide & Project Docs
- AdvancedSettingsFragment
- Trim Activity Playback
- Quick Settings Fragment
- App Launcher Icons (hdpi/xhdpi/xxhdpi)
- AdvancedSettingsFragment
- Floating Dock Service
- Recording Countdown Timer
- ViewPager Adapter
- Adaptive Icon Foreground Branding
- MainPreferenceFragment
- Log Utilities
- Instrumented Test
- Instrumented Test (duplicate)
- Unit Test
- Vault Subsystem (docs hyperedge)
- GitHub Issue Triage Workflow
- Gradle Wrapper Script
- Unit Test (duplicate)
- Round Launcher Icon (xxhdpi)
- Manifest & Launcher Icon (mdpi)
- .getFileName
- Play Store Icon & Brand Identity
- Foreground Icon Recording Dot
- .applyTo
- HBRecorder Error Constants
- Test
- PinManager
- Architecture
- Implementation Plan - Resolve Advertising ID Declaration Conflict
- .setOnClickListeners
- VideoPlayerActivity
- Walkthrough - Privacy Policy Alignment
- HBRecorderListener
- HBRecorderListener
- build.gradle
- .formatElapsed_minutesThenHours
- CLAUDE.md
- IBinder
- RequiresApi
- SuppressLint

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 55 edges
2. `HBRecorder` - 48 edges
3. `RecordingController` - 46 edges
4. `ScreenRecordService` - 46 edges
5. `FloatingDockService` - 41 edges
6. `RecordingSettings` - 34 edges
7. `VaultActivity` - 33 edges
8. `RecordingItem` - 31 edges
9. `HBRecorderCodecInfo` - 29 edges
10. `FrameRelay` - 26 edges

## Surprising Connections (you probably didn't know these)
- `ScreenRecordService` --references--> `Callback`  [EXTRACTED]
  hbrecorder/src/main/java/com/hbisoft/hbrecorder/ScreenRecordService.java → app/src/main/java/com/ss/Misty_Screen_Recoder_lite/VaultManager.java
- `MIT License (HBiSoft)` --conceptually_related_to--> `HBRecorder Library README`  [INFERRED]
  License.txt → README.md
- `HBRecorder Library README` --conceptually_related_to--> `JitPack Build Configuration`  [EXTRACTED]
  README.md → jitpack.yml
- `App Launcher Icon (hdpi)` --represents_app_identity_of--> `Misty Screen Recorder (lite) app`  [INFERRED]
  app/src/main/res/mipmap-hdpi/ic_launcher.png → app/src/main/res/drawable/icon.png
- `Video Camera + Red Record Dot Visual Motif` --symbolizes_purpose_of--> `Misty Screen Recorder (lite) app`  [INFERRED]
  app/src/main/res/mipmap-hdpi/ic_launcher.png → app/src/main/res/drawable/icon.png

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **GitHub Issue Triage Workflow** — github_issue_template_bug_report, github_issue_template_feature_request, github_issue_template_question, github_stale [INFERRED 0.85]

## Communities (51 total, 16 thin omitted)

### Community 0 - "NotificationReceiver.java"
Cohesion: 0.43
Nodes (5): BroadcastReceiver, Context, Intent, Override, NotificationReceiver

### Community 1 - "Trim Utilities & Video Editing"
Cohesion: 0.06
Nodes (26): AudioRecord, BufferInfo, Builder, DisplayListener, InternalAudioCapture, MediaMuxer, MediaProjection, RequiresApi (+18 more)

### Community 2 - "File Naming & Output Watching"
Cohesion: 0.28
Nodes (3): Context, RequiresApi, Uri

### Community 3 - "Recordings Library UI"
Cohesion: 0.17
Nodes (13): Adapter, Handler, ImageView, Override, TextView, View, ViewGroup, Listener (+5 more)

### Community 4 - "Recording Settings & Format Config"
Cohesion: 0.12
Nodes (6): DisplayMetrics, HBRecorderCodecInfo, Context, RequiresApi, RecordingInfo, MediaCodecInfo

### Community 5 - "App Init & PIN Security"
Cohesion: 0.12
Nodes (16): Bundle, Handler, Intent, Override, TextView, View, Step, CREATE (+8 more)

### Community 6 - "Vault Encryption & Storage"
Cohesion: 0.09
Nodes (10): LogUtils, VaultCrypto, Callback, FileCallback, Context, Handler, Uri, VaultItem (+2 more)

### Community 7 - "Audio Source Guide & Project Docs"
Cohesion: 0.20
Nodes (9): Audio Source Guide, How system audio works, Limitations, Verifying, JitPack Build Configuration, MIT License (HBiSoft), HBRecorder Library README, HBRecorder Custom Settings API (+1 more)

### Community 8 - "AdvancedSettingsFragment"
Cohesion: 0.06
Nodes (20): Override, MyApplication, Context, Handler, HBRecorder, Intent, Override, Uri (+12 more)

### Community 9 - "Trim Activity Playback"
Cohesion: 0.17
Nodes (12): Bundle, Configuration, Context, ExoPlayer, Intent, MaterialButton, Override, TextView (+4 more)

### Community 10 - "Quick Settings Fragment"
Cohesion: 0.21
Nodes (7): Bundle, Intent, Override, TextView, RecordingsActivity, RecyclerView, Snackbar

### Community 11 - "App Launcher Icons (hdpi/xhdpi/xxhdpi)"
Cohesion: 0.11
Nodes (21): Misty Screen Recorder (lite) Android app, icon.png (App Icon), App Launcher Icon (hdpi), ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app, ic_launcher_round.png (mdpi), ic_launcher.png (xhdpi launcher icon), ic_launcher_foreground.png (xhdpi), ic_launcher_round.png (xhdpi round launcher icon) (+13 more)

### Community 12 - "AdvancedSettingsFragment"
Cohesion: 0.11
Nodes (12): EGLContext, EGLDisplay, EGLSurface, FloatBuffer, HandlerThread, FramePacer, FrameRelay, Handler (+4 more)

### Community 13 - "Floating Dock Service"
Cohesion: 0.12
Nodes (17): BubbleTouchListener, FloatingDockService, Configuration, Handler, ImageView, Intent, Override, TextView (+9 more)

### Community 14 - "Recording Countdown Timer"
Cohesion: 0.22
Nodes (3): Countdown, Timer, TimerTask

### Community 16 - "Adaptive Icon Foreground Branding"
Cohesion: 0.25
Nodes (9): Misty Screen Recorder (lite) app (com.ss.Misty_Screen_Recoder_lite), ic_launcher_foreground.png (mipmap-hdpi), ic_launcher_foreground.png (mdpi), ic_launcher_foreground.png (xxhdpi) - adaptive icon foreground layer, Android Adaptive Icon (foreground/background layer system), Camcorder/video-camera icon motif (white body, red record circle, triangular lens flap), Japan flag (Nisshoki) visual motif — white field with centered red disc, Misty Screen Recorder (lite) app branding/identity (+1 more)

### Community 17 - "MainPreferenceFragment"
Cohesion: 0.09
Nodes (15): CustomQuality, Context, SharedPreferences, CustomQualityActivity, Bundle, Override, TextView, View (+7 more)

### Community 18 - "Log Utilities"
Cohesion: 0.07
Nodes (18): Context, Uri, TrimUtils, ByteBuffer, FileChannel, AvMuxer, FileDescriptor, MediaMuxer (+10 more)

### Community 19 - "Instrumented Test"
Cohesion: 0.60
Nodes (3): ExampleInstrumentedTest, RunWith, Test

### Community 20 - "Instrumented Test (duplicate)"
Cohesion: 0.60
Nodes (3): ExampleInstrumentedTest, RunWith, Test

### Community 22 - "Vault Subsystem (docs hyperedge)"
Cohesion: 0.18
Nodes (5): FileObserver, Override, SingleFileObserver, Override, MyListener

### Community 24 - "Gradle Wrapper Script"
Cohesion: 0.83
Nodes (3): gradlew script, die(), warn()

### Community 26 - "Round Launcher Icon (xxhdpi)"
Cohesion: 0.67
Nodes (3): Round adaptive launcher icon (concept), ic_launcher_round.png (xxhdpi), Misty Screen Recorder (lite) app

### Community 28 - ".getFileName"
Cohesion: 0.20
Nodes (5): Context, Uri, RecordingItem, Pattern, VaultItem

### Community 34 - "Test"
Cohesion: 0.10
Nodes (7): Context, HBRecorder, SharedPreferences, RecordingSettings, Video, Test, RecordingSettingsTest

### Community 36 - "PinManager"
Cohesion: 0.23
Nodes (5): Context, SharedPreferences, PinManager, Test, PinManagerTest

### Community 37 - "Architecture"
Cohesion: 0.18
Nodes (9): Architecture, Floating dock (floating controls), Logging, Project overview, Quick Settings tile, Recording pipeline, Recordings library & playback, Signing / release (+1 more)

### Community 38 - "Implementation Plan - Resolve Advertising ID Declaration Conflict"
Cohesion: 0.22
Nodes (8): Documentation & Compliance, Implementation Plan - Resolve Advertising ID Declaration Conflict, Manual Verification, [MODIFY] [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), [MODIFY] [strings.xml](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/app/src/main/res/values/strings.xml), Proposed Changes, User Review Required, Verification Plan

### Community 39 - ".setOnClickListeners"
Cohesion: 0.06
Nodes (16): AlertDialog, ChoiceSheet, AppCompatActivity, View, ViewGroup, Bundle, Handler, Intent (+8 more)

### Community 40 - "VideoPlayerActivity"
Cohesion: 0.22
Nodes (9): Bundle, Context, ExoPlayer, Intent, Override, Uri, VideoPlayerActivity, OptIn (+1 more)

### Community 41 - "Walkthrough - Privacy Policy Alignment"
Cohesion: 0.33
Nodes (5): Changes Made, Documentation, Next Steps for You, [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), Walkthrough - Privacy Policy Alignment

### Community 44 - "build.gradle"
Cohesion: 0.35
Nodes (3): Context, RecordingsLoader, WorkerThread

## Ambiguous Edges - Review These
- `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as
- `ic_launcher_round.png (xhdpi round launcher icon)` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as

## Knowledge Gaps
- **44 isolated node(s):** `How system audio works`, `Limitations`, `Verifying`, `Project overview`, `Recording pipeline` (+39 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **16 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **What is the exact relationship between `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **What is the exact relationship between `ic_launcher_round.png (xhdpi round launcher icon)` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **Why does `ScreenRecordService` connect `Trim Utilities & Video Editing` to `AdvancedSettingsFragment`, `Vault Encryption & Storage`, `.applyTo`?**
  _High betweenness centrality (0.138) - this node is a cross-community bridge._
- **Why does `HBRecorder` connect `.applyTo` to `File Naming & Output Watching`, `Recording Settings & Format Config`, `HBRecorderListener`, `Recording Countdown Timer`, `ViewPager Adapter`, `Vault Subsystem (docs hyperedge)`?**
  _High betweenness centrality (0.107) - this node is a cross-community bridge._
- **Why does `MainActivity` connect `.setOnClickListeners` to `AdvancedSettingsFragment`, `MainPreferenceFragment`, `Recordings Library UI`?**
  _High betweenness centrality (0.100) - this node is a cross-community bridge._
- **What connects `How system audio works`, `Limitations`, `Verifying` to the rest of the system?**
  _44 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Trim Utilities & Video Editing` be split into smaller, more focused modules?**
  _Cohesion score 0.06479081821547575 - nodes in this community are weakly interconnected._