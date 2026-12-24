# Graph Report - Misty-Screen-Recoder(lite)  (2026-12-23)

## Corpus Check
- 63 files · ~38,367 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 895 nodes · 2085 edges · 44 communities (34 shown, 10 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 201 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `cd4b08d0`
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
- Recordings Pipeline (docs hyperedge)
- Play Store Icon & Brand Identity
- Foreground Icon Recording Dot
- HBRecorder Error Constants
- Test
- Architecture
- Implementation Plan - Resolve Advertising ID Declaration Conflict
- .setOnClickListeners
- Walkthrough - Privacy Policy Alignment
- HBRecorderListener
- HBRecorderListener
- CLAUDE.md

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 55 edges
2. `HBRecorder` - 55 edges
3. `ScreenRecordService` - 46 edges
4. `RecordingController` - 43 edges
5. `FloatingDockService` - 41 edges
6. `RecordingSettings` - 34 edges
7. `RecordingItem` - 31 edges
8. `HBRecorderCodecInfo` - 31 edges
9. `VaultActivity` - 29 edges
10. `FrameRelay` - 26 edges

## Surprising Connections (you probably didn't know these)
- `AndroidManifest.xml (app module)` --references_as_roundIcon--> `ic_launcher_round.png (mdpi)`  [AMBIGUOUS]
  app/src/main/AndroidManifest.xml → app/src/main/res/mipmap-mdpi/ic_launcher_round.png
- `AndroidManifest.xml (app module)` --declares_round_launcher_icon--> `ic_launcher_round.png (xxxhdpi)`  [INFERRED]
  app/src/main/AndroidManifest.xml → app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png
- `RecordingController` --references--> `HBRecorder`  [EXTRACTED]
  app/src/main/java/com/ss/Misty_Screen_Recoder_lite/RecordingController.java → hbrecorder/src/main/java/com/hbisoft/hbrecorder/HBRecorder.java
- `RecordingController` --implements--> `HBRecorderListener`  [EXTRACTED]
  app/src/main/java/com/ss/Misty_Screen_Recoder_lite/RecordingController.java → hbrecorder/src/main/java/com/hbisoft/hbrecorder/HBRecorderListener.java
- `ScreenRecordService` --references--> `Callback`  [EXTRACTED]
  hbrecorder/src/main/java/com/hbisoft/hbrecorder/ScreenRecordService.java → app/src/main/java/com/ss/Misty_Screen_Recoder_lite/VaultManager.java

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **GitHub Issue Triage Workflow** — github_issue_template_bug_report, github_issue_template_feature_request, github_issue_template_question, github_stale [INFERRED 0.85]

## Communities (44 total, 10 thin omitted)

### Community 0 - "NotificationReceiver.java"
Cohesion: 0.43
Nodes (5): BroadcastReceiver, Context, Intent, Override, NotificationReceiver

### Community 1 - "Trim Utilities & Video Editing"
Cohesion: 0.06
Nodes (26): AudioRecord, BufferInfo, Builder, DisplayListener, InternalAudioCapture, MediaMuxer, MediaProjection, RequiresApi (+18 more)

### Community 2 - "File Naming & Output Watching"
Cohesion: 0.12
Nodes (4): HBRecorder, Context, RequiresApi, Uri

### Community 3 - "Recordings Library UI"
Cohesion: 0.07
Nodes (27): Adapter, Context, Uri, RecordingItem, Bundle, Intent, Override, TextView (+19 more)

### Community 4 - "Recording Settings & Format Config"
Cohesion: 0.10
Nodes (8): SharedPreferences, Video, DisplayMetrics, HBRecorderCodecInfo, Context, RequiresApi, RecordingInfo, MediaCodecInfo

### Community 5 - "App Init & PIN Security"
Cohesion: 0.08
Nodes (19): Context, SharedPreferences, PinManager, Bundle, Handler, Override, TextView, View (+11 more)

### Community 6 - "Vault Encryption & Storage"
Cohesion: 0.09
Nodes (10): LogUtils, VaultCrypto, Callback, FileCallback, Context, Handler, Uri, VaultItem (+2 more)

### Community 7 - "Audio Source Guide & Project Docs"
Cohesion: 0.20
Nodes (9): Audio Source Guide, How system audio works, Limitations, Verifying, JitPack Build Configuration, MIT License (HBiSoft), HBRecorder Library README, HBRecorder Custom Settings API (+1 more)

### Community 8 - "AdvancedSettingsFragment"
Cohesion: 0.07
Nodes (15): Context, Handler, Intent, Override, RequiresApi, Uri, RecordingController, Ui (+7 more)

### Community 9 - "Trim Activity Playback"
Cohesion: 0.11
Nodes (19): Bundle, Context, ExoPlayer, Intent, MaterialButton, Override, TextView, Uri (+11 more)

### Community 10 - "Quick Settings Fragment"
Cohesion: 0.23
Nodes (6): ByteBuffer, FileChannel, Mp4Rotation, Test, Mp4RotationTest, TemporaryFolder

### Community 11 - "App Launcher Icons (hdpi/xhdpi/xxhdpi)"
Cohesion: 0.11
Nodes (22): Misty Screen Recorder (lite) Android app, AndroidManifest.xml (app module), icon.png (App Icon), App Launcher Icon (hdpi), ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app, ic_launcher_round.png (mdpi), ic_launcher.png (xhdpi launcher icon), ic_launcher_foreground.png (xhdpi) (+14 more)

### Community 12 - "AdvancedSettingsFragment"
Cohesion: 0.11
Nodes (12): EGLContext, EGLDisplay, EGLSurface, FloatBuffer, HandlerThread, FramePacer, FrameRelay, Handler (+4 more)

### Community 13 - "Floating Dock Service"
Cohesion: 0.09
Nodes (20): BubbleTouchListener, FloatingDockService, Configuration, Handler, IBinder, ImageView, Intent, Override (+12 more)

### Community 14 - "Recording Countdown Timer"
Cohesion: 0.22
Nodes (3): Countdown, Timer, TimerTask

### Community 16 - "Adaptive Icon Foreground Branding"
Cohesion: 0.25
Nodes (9): Misty Screen Recorder (lite) app (com.ss.Misty_Screen_Recoder_lite), ic_launcher_foreground.png (mipmap-hdpi), ic_launcher_foreground.png (mdpi), ic_launcher_foreground.png (xxhdpi) - adaptive icon foreground layer, Android Adaptive Icon (foreground/background layer system), Camcorder/video-camera icon motif (white body, red record circle, triangular lens flap), Japan flag (Nisshoki) visual motif — white field with centered red disc, Misty Screen Recorder (lite) app branding/identity (+1 more)

### Community 17 - "MainPreferenceFragment"
Cohesion: 0.16
Nodes (8): TextView, View, ViewGroup, OnToggle, SettingRow, Bundle, Override, SettingsActivity

### Community 18 - "Log Utilities"
Cohesion: 0.11
Nodes (12): Context, Uri, TrimUtils, AvMuxer, FileDescriptor, MediaMuxer, RequiresApi, Context (+4 more)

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

### Community 27 - "Manifest & Launcher Icon (mdpi)"
Cohesion: 0.67
Nodes (3): AndroidManifest.xml (app module), ic_launcher.png (mdpi launcher icon), Video camera launcher icon branding concept (red circular camera glyph on dark purple rounded-square background)

### Community 28 - "Recordings Pipeline (docs hyperedge)"
Cohesion: 0.40
Nodes (3): Override, MyApplication, Application

### Community 34 - "Test"
Cohesion: 0.08
Nodes (9): CustomQuality, Context, SharedPreferences, CustomQualityActivity, Bundle, Override, RecordingSettings, Test (+1 more)

### Community 37 - "Architecture"
Cohesion: 0.18
Nodes (9): Architecture, Floating dock (floating controls), Logging, Project overview, Quick Settings tile, Recording pipeline, Recordings library & playback, Signing / release (+1 more)

### Community 38 - "Implementation Plan - Resolve Advertising ID Declaration Conflict"
Cohesion: 0.22
Nodes (8): Documentation & Compliance, Implementation Plan - Resolve Advertising ID Declaration Conflict, Manual Verification, [MODIFY] [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), [MODIFY] [strings.xml](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/app/src/main/res/values/strings.xml), Proposed Changes, User Review Required, Verification Plan

### Community 39 - ".setOnClickListeners"
Cohesion: 0.06
Nodes (16): AlertDialog, ChoiceSheet, AppCompatActivity, View, ViewGroup, Bundle, Handler, Intent (+8 more)

### Community 41 - "Walkthrough - Privacy Policy Alignment"
Cohesion: 0.33
Nodes (5): Changes Made, Documentation, Next Steps for You, [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), Walkthrough - Privacy Policy Alignment

## Ambiguous Edges - Review These
- `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as
- `ic_launcher_round.png (mdpi)` → `AndroidManifest.xml (app module)`  [AMBIGUOUS]
  app/src/main/res/mipmap-mdpi/ic_launcher_round.png · relation: references_as_roundIcon
- `ic_launcher_round.png (xhdpi round launcher icon)` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as

## Knowledge Gaps
- **43 isolated node(s):** `UNLOCK`, `CREATE`, `REPEAT`, `Constants`, `User Review Required` (+38 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **10 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **What is the exact relationship between `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **What is the exact relationship between `ic_launcher_round.png (mdpi)` and `AndroidManifest.xml (app module)`?**
  _Edge tagged AMBIGUOUS (relation: references_as_roundIcon) - confidence is low._
- **What is the exact relationship between `ic_launcher_round.png (xhdpi round launcher icon)` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **Why does `ScreenRecordService` connect `Trim Utilities & Video Editing` to `File Naming & Output Watching`, `AdvancedSettingsFragment`, `Vault Encryption & Storage`?**
  _High betweenness centrality (0.137) - this node is a cross-community bridge._
- **Why does `HBRecorder` connect `File Naming & Output Watching` to `Recording Settings & Format Config`, `.setOnClickListeners`, `AdvancedSettingsFragment`, `HBRecorderListener`, `Recording Countdown Timer`, `ViewPager Adapter`, `Vault Subsystem (docs hyperedge)`, `.applyTo`?**
  _High betweenness centrality (0.123) - this node is a cross-community bridge._
- **Why does `RecordingController` connect `AdvancedSettingsFragment` to `File Naming & Output Watching`, `.setOnClickListeners`, `HBRecorderListener`, `Floating Dock Service`, `ViewPager Adapter`, `Log Utilities`?**
  _High betweenness centrality (0.109) - this node is a cross-community bridge._
- **What connects `UNLOCK`, `CREATE`, `REPEAT` to the rest of the system?**
  _43 weakly-connected nodes found - possible documentation gaps or missing edges._