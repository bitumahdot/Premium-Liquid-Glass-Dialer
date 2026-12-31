# Independent QA & Static Analysis Review (`GEMINI_REVIEW.md`)

> **Transparency Notice:** No `GEMINI_API_KEY` environment variable or Gemini inference integration was available in this build environment (`GEMINI_API_KEY_PRESENT=no`). Per execution rules, no external Gemini API call was fabricated. Equivalent comprehensive **local static analysis**, **Kotlin/Compose compilation**, **Android Lint**, **R8 minification & resource shrinking**, **APK binary inspection (`aapt2` / `apksigner`)**, and **automated JVM unit testing** were executed.

## 1. Scope Inspected

- All Kotlin sources under `app/src/main/java/com/my/dialer/` (20 source files replacing the legacy 5,174-line monolith and 5 Sketchware Java files)
- Gradle configuration (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `app/proguard-rules.pro`)
- `app/src/main/AndroidManifest.xml`
- Haze `2.2.0` API usage (`rememberHazeState`, `hazeSource`, `HazeInput.Sources`, `hazeGlass`, `hazeBlur`, `GlassStyle.regular`, `HazePerformanceMode.Balanced`)
- Resource integrity, SDK compatibility (`minSdk 26`, `targetSdk 35`, `compileSdk 37`), lifecycle & memory safety, accessibility semantics, and animation performance

## 2. Issues Identified & Fixed During QA Pass

| ID | Category | File & Reference | Finding | Fix Applied | Status |
| --- | --- | --- | --- | --- | --- |
| Q-01 | Manifest / Runtime Crash | `AndroidManifest.xml:84, 100` | Lint `[MissingClass]`: after moving Telecom classes into `com.my.dialer.telecom`, manifest still referenced `.DialerInCallService` and `.CallActionReceiver`. Would fail incoming calls and notification actions at runtime. | Updated manifest entries and `app/proguard-rules.pro` keep rules to `com.my.dialer.telecom.DialerInCallService` and `com.my.dialer.telecom.CallActionReceiver`. | **Fixed** |
| Q-02 | API Compatibility Crash | `telecom/DialerInCallService.kt:106` | Lint `[NewApi]`: `call.details?.state` requires API 31 (`Build.VERSION_CODES.S`), risking `NoSuchMethodError` on Android 8.0–11 (API 26–30). | Added `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` guard falling back to `@Suppress("DEPRECATION") call.state`. | **Fixed** |
| Q-03 | Over-Permissioning | `AndroidManifest.xml:23` | Lint `[ProtectedPermissions]`: `PACKAGE_USAGE_STATS` is a special protected permission no longer required by the app. | Removed `PACKAGE_USAGE_STATS` from manifest, removed unused `hasUsageAccess()` / deprecated `unsafeCheckOpNoThrow()`, and updated Settings copy accurately. | **Fixed** |
| Q-04 | Lifecycle / Call State | `IncomingCallActivity.kt:83-92` | Remote disconnect while `IncomingCallActivity` was open could leave the call screen displayed if the activity missed the transition. | Added `LaunchedEffect(liveSnap)` tracking `sawLiveCall` to stop recording quietly and `finish()` once Telecom emits `null`. | **Fixed** |
| Q-05 | Configuration Change UX | `DialerAppActivity.kt:118, 193-196` | `requestedEssentialOnce` reset on device rotation, risking repeated permission prompts. | Saved and restored `requested_essential_once` in `onSaveInstanceState`. | **Fixed** |
| Q-06 | Compose Overload Ambiguity | `ui/screens/KeypadScreen.kt:386` | `AnimatedVisibility` inside `Row -> Box` collided with `RowScope.AnimatedVisibility`. | Explicitly qualified `androidx.compose.animation.AnimatedVisibility`. | **Fixed** |
| Q-07 | Haze 2.2.0 API Mismatch | `ui/theme/GlassStyles.kt:32-104` | `edgeOutline` expects `Dp` width and has no `alpha` parameter. | Updated all 4 glass style factories to `width = 1.dp` matching Haze `2.2.0`. | **Fixed** |
| Q-08 | Android API Lookup | `telecom/TelecomHelper.kt:91` | `voiceMailNumber` belongs to `TelephonyManager`, not `TelecomManager`. | Switched voicemail lookup to `Context.TELEPHONY_SERVICE` / `TelephonyManager`. | **Fixed** |
| Q-09 | Obsolete SDK Guards | `CallNotificationManager.kt:39`, `CallReminderScheduler.kt:48` | Lint `[ObsoleteSdkInt]`: `SDK_INT >= O` is redundant when `minSdk = 26`. | Removed redundant checks. | **Fixed** |
| Q-10 | Compiler Warning Cleanup | `DialerInCallService.kt:128, 322` | Lint `[SwitchIntDef]` and deprecation warning on `unsafeCheckOpNoThrow`. | Added explicit `STATE_RINGING` / `STATE_DIALING` / `STATE_CONNECTING` / `else` branches and removed dead helper + unused imports. | **Fixed** |

## 3. Verification Results After Fixes

- **Kotlin Compilation (`compileDebugKotlin`, `compileReleaseKotlin`):** Passed — 0 errors, 0 Kotlin warnings.
- **Unit Tests (`./gradlew test` — `DialerFormatterTest`):** 10 tests, 10 passed, 0 failed, 0 skipped (0.075 s).
- **Android Lint (`./gradlew lint`):** **0 errors**, 239 warnings (down from 4 errors, 242 warnings).
- **R8 Minification & Resource Shrinking (`minifyReleaseWithR8`, `convertShrunkResourcesToBinaryRelease`):** Passed.
- **APK Binary & Native Libs:** `app-release-unsigned.apk` (1.6 MB), zero legacy `libnativegauss.so`, only `libandroidx.graphics.path.so` across `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.

## 4. Remaining Warnings & Known Non-Blocking Items

1. **Unused legacy drawable/layout resources (`[UnusedResources]`, 119 warnings):** Several original XML drawables and notification layouts from the imported project remain on disk (notification layouts are used on API 26–30; unused legacy drawables are stripped cleanly from the release APK by `isShrinkResources = true`).
2. **Hardcoded UI strings (`[HardcodedText]`, 27 warnings):** Compose UI strings and fallback notification labels are inline English strings; extracting them to `strings.xml` would enable multi-language localization in a follow-up pass.
3. **`[ModifierParameter]` (3 warnings in `GlassComponents.kt`):** Cosmetic Compose convention advising `modifier: Modifier = Modifier` be the first optional parameter on 3 helper composables.
4. **`[StaticFieldLeak]` (2 warnings in `FloatingCallPopupManager.kt`):** `FloatingCallPopupManager` holds a reference to the active `WindowManager` overlay `popupView` strictly while visible and clears it immediately in `detachImmediateInternal()`. Refactoring to `WeakReference<View>` is safe optional polish.
5. **Hardware Call Verification:** Full end-to-end cellular calling, lock-screen wake, Bluetooth SCO audio, and real IVR DTMF transmission cannot be executed in a headless Linux container without a SIM-equipped Android device or emulator.
6. **Unsigned Release APK:** No release keystore secrets are present in this environment; `app-release-unsigned.apk` is intentionally unsigned.
