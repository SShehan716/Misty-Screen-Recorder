# Graph Report - Misty-Screen-Recoder(lite)  (2026-12-23)

## Corpus Check
- 56 files · ~35,181 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 842 nodes · 1778 edges · 63 communities (37 shown, 26 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 117 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `6074153f`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- NotificationReceiver.java
- Trim Utilities & Video Editing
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
- .applyTo
- HBRecorder Error Constants
- Test
- RecordingSettings
- Architecture
- Implementation Plan - Resolve Advertising ID Declaration Conflict
- .setOnClickListeners
- RecordingController
- Walkthrough - Privacy Policy Alignment
- HBRecorderListener
- HBRecorderListener
- MyApplication
- CheckBox
- CLAUDE.md
- LayoutInflater
- Nullable
- View
- ViewGroup
- ChipGroup
- Menu
- MenuItem
- TextView
- Context
- SharedPreferences
- Handler
- IBinder
- MediaProjection
- RequiresApi
- Uri

## God Nodes (most connected - your core abstractions)
1. `HBRecorder` - 51 edges
2. `MainActivity` - 45 edges
3. `FloatingDockService` - 41 edges
4. `RecordingController` - 41 edges
5. `ScreenRecordService` - 40 edges
6. `HBRecorderCodecInfo` - 28 edges
7. `RecordingSettings` - 27 edges
8. `RecordingsActivity` - 26 edges
9. `AdvancedSettingsFragment` - 25 edges
10. `RecordingItem` - 24 edges

## Surprising Connections (you probably didn't know these)
- `AndroidManifest.xml (app module)` --references_as_roundIcon--> `ic_launcher_round.png (mdpi)`  [AMBIGUOUS]
  app/src/main/AndroidManifest.xml → app/src/main/res/mipmap-mdpi/ic_launcher_round.png
- `AndroidManifest.xml (app module)` --declares_round_launcher_icon--> `ic_launcher_round.png (xxxhdpi)`  [INFERRED]
  app/src/main/AndroidManifest.xml → app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png
- `RecordingController` --references--> `HBRecorder`  [EXTRACTED]
  app/src/main/java/com/ss/Misty_Screen_Recoder_lite/RecordingController.java → hbrecorder/src/main/java/com/hbisoft/hbrecorder/HBRecorder.java
- `RecordingController` --implements--> `HBRecorderListener`  [EXTRACTED]
  app/src/main/java/com/ss/Misty_Screen_Recoder_lite/RecordingController.java → hbrecorder/src/main/java/com/hbisoft/hbrecorder/HBRecorderListener.java
- `MIT License (HBiSoft)` --conceptually_related_to--> `HBRecorder Library README`  [INFERRED]
  License.txt → README.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **GitHub Issue Triage Workflow** — github_issue_template_bug_report, github_issue_template_feature_request, github_issue_template_question, github_stale [INFERRED 0.85]

## Communities (63 total, 26 thin omitted)

### Community 0 - "NotificationReceiver.java"
Cohesion: 0.43
Nodes (5): BroadcastReceiver, Context, Intent, Override, NotificationReceiver

### Community 1 - "Trim Utilities & Video Editing"
Cohesion: 0.11
Nodes (18): Builder, Callback, Handler, Bundle, Intent, Override, ScreenRecordService, icon.png (hbrecorder record/focus icon) (+10 more)

### Community 3 - "Recordings Library UI"
Cohesion: 0.08
Nodes (23): Adapter, Uri, RecordingItem, Bundle, Intent, Menu, MenuItem, Override (+15 more)

### Community 4 - "Recording Settings & Format Config"
Cohesion: 0.11
Nodes (6): Configuration, HBRecorderCodecInfo, Context, RequiresApi, RecordingInfo, MediaCodecInfo

### Community 5 - "App Init & PIN Security"
Cohesion: 0.10
Nodes (13): Context, SharedPreferences, PinManager, Bundle, Menu, MenuItem, Override, TextView (+5 more)

### Community 6 - "Vault Encryption & Storage"
Cohesion: 0.11
Nodes (9): VaultCrypto, Callback, FileCallback, Context, Handler, Uri, VaultItem, VaultManager (+1 more)

### Community 7 - "Audio Source Guide & Project Docs"
Cohesion: 0.20
Nodes (9): Audio Source Guide, How system audio works, Limitations, Verifying, JitPack Build Configuration, MIT License (HBiSoft), HBRecorder Library README, HBRecorder Custom Settings API (+1 more)

### Community 8 - "AdvancedSettingsFragment"
Cohesion: 0.15
Nodes (9): Override, MyApplication, Context, Intent, Override, RecordTileService, Application, SuppressWarnings (+1 more)

### Community 9 - "Trim Activity Playback"
Cohesion: 0.13
Nodes (16): Bundle, ExoPlayer, Override, TextView, Uri, TrimActivity, Bundle, ExoPlayer (+8 more)

### Community 10 - "Quick Settings Fragment"
Cohesion: 0.13
Nodes (12): Bundle, CheckBox, ChipGroup, LayoutInflater, Nullable, Override, View, ViewGroup (+4 more)

### Community 11 - "App Launcher Icons (hdpi/xhdpi/xxhdpi)"
Cohesion: 0.11
Nodes (22): Misty Screen Recorder (lite) Android app, AndroidManifest.xml (app module), icon.png (App Icon), App Launcher Icon (hdpi), ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app, ic_launcher_round.png (mdpi), ic_launcher.png (xhdpi launcher icon), ic_launcher_foreground.png (xhdpi) (+14 more)

### Community 12 - "AdvancedSettingsFragment"
Cohesion: 0.12
Nodes (12): AdvancedSettingsFragment, Bundle, Override, OnSettingsChangedListener, AutoCompleteTextView, CheckBox, LayoutInflater, Nullable (+4 more)

### Community 13 - "Floating Dock Service"
Cohesion: 0.08
Nodes (19): BubbleTouchListener, FloatingDockService, Handler, IBinder, ImageView, Intent, Nullable, Override (+11 more)

### Community 14 - "Recording Countdown Timer"
Cohesion: 0.22
Nodes (3): Countdown, Timer, TimerTask

### Community 15 - "ViewPager Adapter"
Cohesion: 0.27
Nodes (6): Fragment, NonNull, Override, ViewPagerAdapter, FragmentActivity, FragmentStateAdapter

### Community 16 - "Adaptive Icon Foreground Branding"
Cohesion: 0.25
Nodes (9): Misty Screen Recorder (lite) app (com.ss.Misty_Screen_Recoder_lite), ic_launcher_foreground.png (mipmap-hdpi), ic_launcher_foreground.png (mdpi), ic_launcher_foreground.png (xxhdpi) - adaptive icon foreground layer, Android Adaptive Icon (foreground/background layer system), Camcorder/video-camera icon motif (white body, red record circle, triangular lens flap), Japan flag (Nisshoki) visual motif — white field with centered red disc, Misty Screen Recorder (lite) app branding/identity (+1 more)

### Community 17 - "MainPreferenceFragment"
Cohesion: 0.19
Nodes (11): Bundle, MenuItem, Override, MainPreferenceFragment, SettingsActivity, ListPreference, OnPreferenceChangeListener, OnPreferenceClickListener (+3 more)

### Community 18 - "Log Utilities"
Cohesion: 0.09
Nodes (16): Context, Uri, TrimUtils, AudioRecord, BufferInfo, AvMuxer, FileDescriptor, MediaMuxer (+8 more)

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

### Community 31 - ".applyTo"
Cohesion: 0.08
Nodes (4): HBRecorder, Context, RequiresApi, Uri

### Community 36 - "RecordingSettings"
Cohesion: 0.13
Nodes (5): RecordingSettings, RecordingSettingsTest, Context, HBRecorder, Test

### Community 37 - "Architecture"
Cohesion: 0.18
Nodes (9): Architecture, Floating dock (floating controls), Logging, Project overview, Quick Settings tile, Recording pipeline, Recordings library & playback, Signing / release (+1 more)

### Community 38 - "Implementation Plan - Resolve Advertising ID Declaration Conflict"
Cohesion: 0.22
Nodes (8): Documentation & Compliance, Implementation Plan - Resolve Advertising ID Declaration Conflict, Manual Verification, [MODIFY] [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), [MODIFY] [strings.xml](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/app/src/main/res/values/strings.xml), Proposed Changes, User Review Required, Verification Plan

### Community 39 - ".setOnClickListeners"
Cohesion: 0.11
Nodes (13): AlertDialog, Bundle, Intent, Override, MainActivity, Button, ChipGroup, Menu (+5 more)

### Community 40 - "RecordingController"
Cohesion: 0.17
Nodes (7): Context, Handler, RequiresApi, Uri, RecordingController, Ui, MainThread

### Community 41 - "Walkthrough - Privacy Policy Alignment"
Cohesion: 0.33
Nodes (5): Changes Made, Documentation, Next Steps for You, [privacy_policy.html](file:///Users/sachinshehan/Documents/Projects/Android Studio- Projects/Misty-Screen-Recoder(lite)/privacy_policy.html), Walkthrough - Privacy Policy Alignment

### Community 43 - "HBRecorderListener"
Cohesion: 0.24
Nodes (3): Intent, HBRecorderListener, RequiresApi

### Community 44 - "MyApplication"
Cohesion: 0.18
Nodes (4): Context, FileDescriptor, RequiresApi, UnsavedRecordings

## Ambiguous Edges - Review These
- `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as
- `ic_launcher_round.png (mdpi)` → `AndroidManifest.xml (app module)`  [AMBIGUOUS]
  app/src/main/res/mipmap-mdpi/ic_launcher_round.png · relation: references_as_roundIcon
- `ic_launcher_round.png (xhdpi round launcher icon)` → `ic_launcher_round.png (xxxhdpi)`  [AMBIGUOUS]
  app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png · relation: same_asset_different_density_as

## Knowledge Gaps
- **40 isolated node(s):** `Project overview`, `Recording pipeline`, `Floating dock (floating controls)`, `Quick Settings tile`, `Recordings library & playback` (+35 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **26 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **What is the exact relationship between `ic_launcher_round.png (mipmap-hdpi): round Android launcher icon, dark indigo/purple filled circle background with a centered white ring/circle outline containing a solid red dot, evoking a camcorder/record-button glyph representing the screen recorder app` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **What is the exact relationship between `ic_launcher_round.png (mdpi)` and `AndroidManifest.xml (app module)`?**
  _Edge tagged AMBIGUOUS (relation: references_as_roundIcon) - confidence is low._
- **What is the exact relationship between `ic_launcher_round.png (xhdpi round launcher icon)` and `ic_launcher_round.png (xxxhdpi)`?**
  _Edge tagged AMBIGUOUS (relation: same_asset_different_density_as) - confidence is low._
- **Why does `HBRecorder` connect `.applyTo` to `File Naming & Output Watching`, `Recording Settings & Format Config`, `RecordingController`, `HBRecorderListener`, `Recording Countdown Timer`, `Vault Subsystem (docs hyperedge)`, `Recordings Pipeline (docs hyperedge)`?**
  _High betweenness centrality (0.117) - this node is a cross-community bridge._
- **Why does `RecordingController` connect `RecordingController` to `File Naming & Output Watching`, `RecordingSettings`, `HBRecorderListener`, `MyApplication`, `Floating Dock Service`, `Recordings Pipeline (docs hyperedge)`, `.applyTo`?**
  _High betweenness centrality (0.090) - this node is a cross-community bridge._
- **Why does `FloatingDockService` connect `Floating Dock Service` to `RecordingController`, `Trim Utilities & Video Editing`, `Trim Activity Playback`?**
  _High betweenness centrality (0.069) - this node is a cross-community bridge._
- **What connects `Project overview`, `Recording pipeline`, `Floating dock (floating controls)` to the rest of the system?**
  _40 weakly-connected nodes found - possible documentation gaps or missing edges._