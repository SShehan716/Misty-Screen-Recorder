# Graph Report - Misty-Screen-Recoder(lite)  (2026-12-25)

## Corpus Check
- 65 files · ~39,812 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 945 nodes · 2090 edges · 54 communities (34 shown, 20 thin omitted)
- Extraction: 91% EXTRACTED · 9% INFERRED · 0% AMBIGUOUS · INFERRED: 178 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `46c2ae94`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotificationReceiver.java
- Trim Utilities & Video Editing
- .options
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
- VideoPlayerActivity.java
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
- .updateScreen
- Play Store Icon & Brand Identity
- Foreground Icon Recording Dot
- .applyTo
- HBRecorder Error Constants
- Test
- Architecture
- Implementation Plan - Resolve Advertising ID Declaration Conflict
- .setOnClickListeners
- .updateChoices
- Walkthrough - Privacy Policy Alignment
- HBRecorderListener
- HBRecorderListener
- MaterialButton
- TextView
- CLAUDE.md
- .getFilePath
- RequiresApi
- SuppressLint
- SharedPreferences
- ExoPlayer
- Test

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 56 edges
2. `HBRecorder` - 52 edges
3. `RecordingController` - 46 edges
4. `ScreenRecordService` - 46 edges
5. `FloatingDockService` - 41 edges
6. `RecordingSettings` - 34 edges
7. `VaultActivity` - 33 edges
8. `HBRecorderCodecInfo` - 31 edges
9. `RecordingItem` - 30 edges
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

## Communities (54 total, 20 thin omitted)

### Community 0 - "NotificationReceiver.java"
Cohesion: 0.43
Nodes (5): BroadcastReceiver, Context, Intent, Override, NotificationReceiver

### Community 1 - "Trim Utilities & Video Editing"
Cohesion: 0.06
Nodes (26): AudioRecord, BufferInfo, Builder, DisplayListener, InternalAudioCapture, MediaMuxer, MediaProjection, RequiresApi (+18 more)

### Community 2 - ".options"
Cohesion: 0.09
Nodes (16): ChoiceSheet, AppCompatActivity, View, ViewGroup, CustomQuality, Context, SharedPreferences, CustomQualityActivity (+8 more)

### Community 3 - "Recordings Library UI"
Cohesion: 0.11
Nodes (10): Activity, Context, ReviewPrompt, Bundle, Override, SettingsActivity, ReviewPromptTest, SettingRow (+2 more)

### Community 4 - "Recording Settings & Format Config"
Cohesion: 0.10
Nodes (8): SharedPreferences, Video, DisplayMetrics, HBRecorderCodecInfo, Context, RequiresApi, RecordingInfo, MediaCodecInfo

### Community 5 - "App Init & PIN Security"
Cohesion: 0.09
Nodes (21): Context, SharedPreferences, PinManager, Bundle, Handler, Intent, Override, TextView (+13 more)

### Community 6 - "Vault Encryption & Storage"
Cohesion: 0.11
Nodes (9): VaultCrypto, Callback, FileCallback, Context, Handler, Uri, VaultItem, VaultManager (+1 more)

### Community 7 - "Audio Source Guide & Project Docs"
Cohesion: 0.20
Nodes (9): Audio Source Guide, How system audio works, Limitations, Verifying, JitPack Build Configuration, MIT License (HBiSoft), HBRecorder Library README, HBRecorder Custom Settings API (+1 more)

### Community 8 - "AdvancedSettingsFragment"
Cohesion: 0.09
Nodes (11): Context, Handler, Intent, Override, Uri, RecordingController, Ui, HBRecorder (+3 more)

### Community 9 - "Trim Activity Playback"
Cohesion: 0.17
Nodes (12): Bundle, Configuration, Context, ExoPlayer, Intent, MaterialButton, Override, TextView (+4 more)

### Community 10 - "Quick Settings Fragment"
Cohesion: 0.06
Nodes (28): Adapter, Context, Uri, RecordingItem, Bundle, Intent, Override, TextView (+20 more)

### Community 11 - "App Launcher Icons (hdpi/xhdpi/xxhdpi)"
Cohesion: 0.11
Nodes (21): Misty Screen Recorder (lite) Android app, icon.png (App Icon), App Launcher Icon (hdpi), ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app, ic_launcher_round.png (mdpi), ic_launcher.png (xhdpi launcher icon), ic_launcher_foreground.png (xhdpi), ic_launcher_round.png (xhdpi round launcher icon) (+13 more)

### Community 12 - "AdvancedSettingsFragment"
Cohesion: 0.11
Nodes (12): EGLContext, EGLDisplay, EGLSurface, FloatBuffer, HandlerThread, FramePacer, FrameRelay, Handler (+4 more)

### Community 13 - "Floating Dock Service"
Cohesion: 0.08
Nodes (20): BubbleTouchListener, FloatingDockService, Configuration, Handler, IBinder, ImageView, Intent, Override (+12 more)

### Community 14 - "Recording Countdown Timer"
Cohesion: 0.22
Nodes (3): Countdown, Timer, TimerTask

### Community 16 - "Adaptive Icon Foreground Branding"
Cohesion: 0.25
Nodes (9): Misty Screen Recorder (lite) app (com.ss.Misty_Screen_Recoder_lite), ic_launcher_foreground.png (mipmap-hdpi), ic_launcher_foreground.png (mdpi), ic_launcher_foreground.png (xxhdpi) - adaptive icon foreground layer, Android Adaptive Icon (foreground/background layer system), Camcorder/video-camera icon motif (white body, red record circle, triangular lens flap), Japan flag (Nisshoki) visual motif — white field with centered red disc, Misty Screen Recorder (lite) app branding/identity (+1 more)

### Community 17 - "VideoPlayerActivity.java"
Cohesion: 0.16
Nodes (12): Bundle, Context, Intent, Override, Uri, VideoPlayerActivity, ExoPlayer, OptIn (+4 more)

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

### Community 31 - ".applyTo"
Cohesion: 0.10
Nodes (4): HBRecorder, Context, RequiresApi, Uri

### Community 34 - "Test"
Cohesion: 0.11
Nodes (4): Context, RecordingSettings, Test, RecordingSettingsTest

### Community 37 - "Architecture"
Cohesion: 0.17
Nodes (10): Architecture, Asking for a rating, Floating dock (floating controls), Logging, Project overview, Quick Settings tile, Recording pipeline, Recordings library & playback (+2 more)

### Community 38 - "Implementation Plan - Resolve Advertising ID Declaration Conflict"
Cohesion: 0.22
Nodes (8): Documentation & Compliance, Implementation Plan - Resolve Advertising ID Declaration Conflict, Manual Verification, [MODIFY] [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), [MODIFY] [strings.xml](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/app/src/main/res/values/strings.xml), Proposed Changes, User Review Required, Verification Plan

### Community 39 - ".setOnClickListeners"
Cohesion: 0.14
Nodes (8): AlertDialog, Bundle, Handler, Intent, Override, MainActivity, ContentObserver, MaterialButton

### Community 41 - "Walkthrough - Privacy Policy Alignment"
Cohesion: 0.33
Nodes (5): Changes Made, Documentation, Next Steps for You, [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), Walkthrough - Privacy Policy Alignment

### Community 50 - "SuppressLint"
Cohesion: 0.15
Nodes (10): Override, MyApplication, Context, Intent, Override, SuppressLint, RecordTileService, Application (+2 more)

## Ambiguous Edges - Review These
- `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as
- `ic_launcher_round.png (xhdpi round launcher icon)` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as

## Knowledge Gaps
- **45 isolated node(s):** `Project overview`, `Recording pipeline`, `Floating dock (floating controls)`, `Quick Settings tile`, `Recordings library & playback` (+40 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **20 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **What is the exact relationship between `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **What is the exact relationship between `ic_launcher_round.png (xhdpi round launcher icon)` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **Why does `ScreenRecordService` connect `Trim Utilities & Video Editing` to `AdvancedSettingsFragment`, `Vault Encryption & Storage`, `.applyTo`?**
  _High betweenness centrality (0.138) - this node is a cross-community bridge._
- **Why does `HBRecorder` connect `.applyTo` to `Recording Settings & Format Config`, `PinManager`, `HBRecorderListener`, `Recording Countdown Timer`, `ViewPager Adapter`, `Vault Subsystem (docs hyperedge)`?**
  _High betweenness centrality (0.113) - this node is a cross-community bridge._
- **Why does `MainActivity` connect `.setOnClickListeners` to `.updateChoices`, `AdvancedSettingsFragment`, `Quick Settings Fragment`, `VideoPlayerActivity.java`, `.updateScreen`?**
  _High betweenness centrality (0.097) - this node is a cross-community bridge._
- **What connects `Project overview`, `Recording pipeline`, `Floating dock (floating controls)` to the rest of the system?**
  _45 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Trim Utilities & Video Editing` be split into smaller, more focused modules?**
  _Cohesion score 0.06385964912280702 - nodes in this community are weakly interconnected._