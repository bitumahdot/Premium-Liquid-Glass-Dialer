# Audit & Bug Report — Uploaded Android Dialer (`com.my.dialer`)

Initial full-project audit performed after extracting `Dialer-h6e7qn.zip` (136 files, 6,898 lines of Kotlin/Java across 8 source files).

> **Note:** Original package name / application ID (`com.my.dialer`), `minSdk = 26`, `targetSdk = 35`, and working Telecom/call-management capabilities are preserved across the migration.

## Summary

| Severity | Count | Key Themes |
| --- | :---: | --- |
| **Critical** | 6 | Broken resource references, missing Gradle wrapper / Kotlin Compose setup, fake/unwired calling controls, NPEs |
| **High** | 12 | Memory leaks, main-thread I/O & bitmap decoding, deprecated APIs on Android 12–16, permission over-requesting |
| **Medium** | 8 | Monolithic 5,174-line file, legacy Sketchware code & `liquidglass` AAR, missing T9 search, calendar boundary bug |
| **Low** | 4 | Accessibility gaps, unused fields, contrast tweaks, hardcoded quick-reply cap |

---

## Critical Bugs

| ID | File & Line | Issue | Impact | Fix Plan |
| --- | --- | --- | --- | --- |
| C-01 | `app/src/main/res/values/styles.xml:3-26` | References nonexistent colors `@color/colorPrimary`, `@color/colorPrimaryDark`, `@color/colorAccent`, `@color/colorControlHighlight`, `@color/colorControlNormal`. | AAPT2 resource link failure and Lint errors. | Replace legacy Sketchware `styles.xml` with clean Material 3 / DayNight themes backed by defined colors. |
| C-02 | `build.gradle:1-25`, `app/build.gradle:1-52`, root dir | Missing Gradle wrapper (`gradlew`, `gradle/wrapper/*`), unused `com.google.gms:google-services:4.4.3`, obsolete `useLibrary 'org.apache.http.legacy'`, `android.enableJetifier=true`, deprecated `rootProject.buildDir`, and `AndroidManifest.xml:3` legacy `package=` attribute alongside `namespace`. | Project cannot be built reproducibly via `./gradlew` in CI or Compose; warnings/failures on AGP 9.x. | Add Gradle 9.5.0 wrapper, version catalog (`gradle/libs.versions.toml`), AGP 9.3.1 (built-in Kotlin + Compose Compiler 2.4.21), remove `google-services` / `apache.http.legacy` / `enableJetifier` / manifest `package=`. |
| C-03 | `app/src/main/java/com/my/dialer/DebugActivity.java:34-37` | `intent.getStringExtra("error")` is dereferenced via `errorMessage.isEmpty()` without a null check. | `NullPointerException` crash when launched without an `"error"` extra. | Remove unused Sketchware `DebugActivity`/`SketchApplication` crash loop (or guard cleanly). |
| C-04 | `app/src/main/java/com/my/dialer/DialerApp.kt:4784-4788` | In-call DTMF keypad only plays a local `ToneGenerator` beep and appends text; never invokes `Call.playDtmfTone(digit)` / `Call.stopDtmfTone()`. | Users cannot navigate IVR phone trees during real calls. | Wire DTMF key presses to `DialerInCallService.playDtmfTone(char)` / `stopDtmfTone()`. |
| C-05 | `app/src/main/java/com/my/dialer/DialerApp.kt:4581-4588` | Bluetooth toggle (`btnBluetooth`) only flips a local boolean and swaps background color — never calls Telecom/AudioManager routing. | Fake audio routing control during live calls. | Wire to `DialerInCallService.setAudioRoute(ROUTE_BLUETOOTH)` (and `requestCallEndpointChange` on API 34+). |
| C-06 | `app/src/main/java/com/my/dialer/DialerApp.kt:724-734` | `isSwipeConfirmCallEnabled` launches `IncomingCallActivity` with `MODE_INCOMING` when initiating an **outgoing** call. | Displays an incoming call screen for user-initiated outgoing calls. | Add explicit `MODE_CONFIRM_OUTGOING` or confirmation bottom sheet with swipe-to-call outgoing UX. |

---

## High-Severity Bugs

| ID | File & Line | Issue | Fix Plan |
| --- | --- | --- | --- |
| H-01 | `DialerApp.kt:2300-2302` | Static `serviceInstance: DialerInCallService?` and `listener: CallStateListener?` hold strong references to Service/Activity. | Store via `WeakReference` and expose immutable `StateFlow<ActiveCallSnapshot?>`. |
| H-02 | `DialerApp.kt:399-448` | `GlassToast` stores a static `Runnable` referencing an Activity `View` on `Looper.getMainLooper()` for up to 2.8 s. | Replace with Compose snackbar/glass toast state bound to composition lifecycle. |
| H-03 | `DialerApp.kt:2699-2707`, `5096-5115` | `applyAppBackdrop()` recreates a `VideoView` on every `onResume()` without calling `stopPlayback()` on the previous instance. | Manage playback cleanly inside `DisposableEffect` tied to `LifecycleEventObserver`. |
| H-04 | `DialerApp.kt:319`, `2713`, `3860`, `5119` | Synchronous main-thread `ImageView.setImageURI(...)` decoding inside `ListView.getView()` and Activities. | Decode and downsample contact/wallpaper bitmaps asynchronously on `Dispatchers.IO` with bounded `LruCache`. |
| H-05 | `DialerApp.kt:1183-1186` | `FloatingCallPopupManager` caches full bitmaps (`cachedAvatarBmp`, `cachedBgBmp`) statically with no clear/eviction. | Clear on dismiss/memory trim and bound dimensions. |
| H-06 | `DialerApp.kt:2478-2495` | `disconnectCallFromUi` clears `currentCall` and cancels notification before Telecom emits `STATE_DISCONNECTED`, leaving `CallPresentationCoordinator` potentially stuck in `DECLINE_REQUESTED` if no popup is shown. | Reset coordinator state safely when popup is absent and keep UI synced with Telecom callback. |
| H-07 | `DialerApp.kt:4640-4693` | `startRecording()` creates an empty `.m4a` file if `prepare()`/`start()` fails; `stopRecordingIfActive()` invokes `GlassToast.show()` inside `onDestroy()`. | Delete partial file on failure and suppress toast/UI updates during teardown. |
| H-08 | `DialerApp.kt:4590-4599`, `4453-4456`, `4474-4482` | `btnVideo`, `btnRemind`, and quick-reply rows only display fake toasts instead of using native Telecom/SMS/notification APIs. | Use `call.reject(true, msg)` or `ACTION_SENDTO` SMS fallback for quick replies; schedule real reminder notification (or remove fake promise and open reminder notification); guard video upgrade on `VideoProfile` capability honestly. |
| H-09 | `AndroidManifest.xml:16-17, 13` | Legacy `BLUETOOTH` missing `android:maxSdkVersion="30"`; `WRITE_CONTACTS` declared but never used; `READ_PHONE_NUMBERS` declared but never requested at runtime. | Add `maxSdkVersion="30"` on `BLUETOOTH`, remove unused `WRITE_CONTACTS` if untouched, request only needed permissions. |
| H-10 | `DialerApp.kt:654-669` | Process-static `promptedPerms` prevents re-checking after user changes settings; requests `RECORD_AUDIO` and `WRITE_CALL_LOG` eagerly at startup. | Use runtime `ActivityResultContracts.RequestMultiplePermissions` / Compose launchers and request `RECORD_AUDIO` just-in-time for call recording. |
| H-11 | `DialerApp.kt:620-635`, `2503` | Uses deprecated `VIBRATOR_SERVICE` (should prefer `VibratorManager` on API 31+) and deprecated `InCallService.setAudioRoute` (should prefer `requestCallEndpointChange` on API 34+). | Add version-branched native API helpers for API 31+ and API 34+. |
| H-12 | `DialerApp.kt:2040-2044` | `FLAG_INSISTENT` is applied even when `silentShadeOnly = true`, and `CH_INCOMING` notification channel has `setSound(null, null)` even when no custom ringtone is configured. | Only apply `FLAG_INSISTENT` when heads-up alert is active; keep custom ringtone silent channel distinct from default system ringing channel. |

---

## Medium-Severity Bugs & Tech Debt

| ID | File & Line | Issue | Fix Plan |
| --- | --- | --- | --- |
| M-01 | `app/libs/liquidglass-vv2.0.11-api21.aar` | Legacy third-party View-based LiquidGlass AAR bundling `libnativegauss.so` (`arm64-v8a`, `armeabi-v7a` only — no `x86_64` ABI). | Remove AAR completely after migrating all screens to official `chrisbanes/haze` 2.2.0. |
| M-02 | `DialerApp.kt` (5,174 lines) | Single monolithic file mixing models, preferences, Telecom service, notifications, dialogs, adapters, and Activities. | Refactor into modular packages: `data/`, `telecom/`, `ui/theme/`, `ui/components/`, `ui/screens/`, `ui/viewmodel/`, `ui/call/`. |
| M-03 | `DialerApp.kt:2932-2934` | Dialer keypad search checks `it.name.lowercase().contains(norm)` where `norm` is digits — T9 matching (`5646` → `John`) does not work at all. | Implement real T9 digit-to-letter matching across names and numbers with unit tests. |
| M-04 | `DialerApp.kt:605-615` | `formatTimestamp()` compares `DAY_OF_YEAR` subtraction, failing across the Dec 31 → Jan 1 year boundary. | Compute local start-of-day difference using `Calendar` / `TimeUnit` / `LocalDate`. |
| M-05 | `DialerApp.kt:3506-3507` | Call log and contacts share a single serialized executor and lack `SecurityException` guards or `isDestroyed` checks. | Migrate to Kotlin Coroutines (`Dispatchers.IO`) + `StateFlow` in `DialerViewModel` with `SecurityException` handling. |
| M-06 | `DialerApp.kt:299-300`, `205-210` | `setSpeedDial` does not validate dialable numbers; `getQuickReplies` is hardcoded and ignores edits; `quickReplyGlassSheet` only displays 3 of 4 replies. | Persist editable quick replies in `ThemeManager`, render all replies, and validate speed-dial numbers. |
| M-07 | `SketchwareUtil.java:24, 93` | `Toast.getView()` returns `null` on API 30+ (NPE); `sortListMap()` has duplicate `<` comparison (`_count1 < _count2 ? -1 : _count1 < _count2 ? 1 : 0`). | Remove dead Sketchware utility files (`MainActivity.java`, `DebugActivity.java`, `SketchApplication.java`, `SketchwareUtil.java`, `FileUtil.java`). |
| M-08 | `app/proguard-rules.pro:1-12` | Release build has `minifyEnabled false` and blanket `-ignorewarnings -dontwarn -dontnote` with legacy Gson rule. | Enable clean Compose/Haze-safe ProGuard rules and review release build settings. |

---

## Low-Severity Issues

| ID | File & Line | Issue |
| --- | --- | --- |
| L-01 | `DialerApp.kt:3651, 4957` | Dead field `posterAnimator` (paused/resumed/cancelled, never instantiated). |
| L-02 | `DialerApp.kt:3222` | Switching theme calls `recreate()`, flashing the UI and resetting scroll/tab state. Compose reactive theme eliminates this completely. |
| L-03 | `app/src/main/res/values-night/colors.xml:20` | `text_on_primary` is `#0B0F17` on `#0A84FF`; verify contrast ratios (use crisp white `#FFFFFF` where appropriate for AA readability). |
| L-04 | `activity_incoming_call.xml`, `view_dialer_tab.xml` | Missing `contentDescription` on several interactive controls; no dedicated Contact Details screen, no Search interface, no long-press contextual menus on Recents/Contacts/Favorites, no long-press `1` voicemail key. |

---

## Verified Build & Toolchain Findings

- **Local SDK:** `platforms/android-37.0` and `build-tools/37.0.0` installed (also `android-34`, `android-35`, `android-36`).
- **JDK:** OpenJDK 21.0.13.
- **Target Dependency Matrix:** Gradle `9.5.0`, AGP `9.3.1` (built-in Kotlin), Kotlin Compose Compiler plugin `2.4.21`, Compose BOM `2026.09.00` (Compose 1.12.1 / Material 3 1.4.0), Haze `2.2.0` (`haze`, `haze-blur`, `haze-blur-materials`, `haze-glass`, `haze-glass-material3`).
- **Note on Gemini QA Review:** Checking environment for Gemini API credentials during Phase 8; no API key is injected in the sandbox, so Phase 8 will document transparent local static analysis + automated tests rather than fabricating an external Gemini review.
