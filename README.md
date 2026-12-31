# Premium Liquid Glass Dialer

A modern, native Android Dialer (`com.my.dialer`) redesigned from the ground up with **Jetpack Compose**, **Material 3**, and **Haze 2.2.0** ([chrisbanes/haze](https://github.com/chrisbanes/haze)) Liquid Glass refraction and blur — preserving real Android Telecom calling, call history, contacts, favorites, default dialer role, floating incoming call banner, custom ringtones, and call wallpapers.

## Features

- **Liquid Glass UI (Light & Dark + System)** powered by `dev.chrisbanes.haze:haze-glass:2.2.0` and `haze-blur:2.2.0`:
  - Floating translucent bottom navigation pill
  - Real-time frosted search bar, dialogs, quick-action menus, keypad circles, and call control dock
  - Calm monochrome/neutral palette with subtle blue highlights and crisp typography
- **All 10 Core Screens**
  1. **Favorites** — quick-dial cards, add-favorite picker, empty state, long-press menu
  2. **Recents** — filter pills (All / Missed / Incoming / Outgoing), swipe-to-call, delete entry / clear history
  3. **Contacts** — alphabetical sections, live T9 + text search bar, add contact, long-press quick menu
  4. **Keypad** — Liquid Glass circular keys, live T9 contact matching, long-press `1` (voicemail), `0` (`+`), `2–9` (speed dial), backspace hold-to-clear
  5. **Settings** — profile, default phone app, live-reactive Light/Dark/System theme, photo/video wallpapers, call wallpaper brightness slider, custom ringtone picker/preview, sounds & haptics, swipe behavior, editable quick responses, speed dial, blocked numbers
  6. **Incoming Call Screen** — slide-to-answer track with haptic threshold, decline pill, real scheduled callback reminder (`AlarmManager`), editable quick-reply rejection (`Call.reject(true, msg)` + SMS fallback), silence toggle
  7. **Outgoing Call Screen** — ringing pulse indicator, speaker, keypad, end call, plus optional slide-to-confirm outgoing dialog
  8. **Active Call Screen** — live chronometer, Mute, real DTMF keypad (`Call.playDtmfTone`), Speaker, real Bluetooth audio routing (`CallEndpoint` on API 34+ / `CallAudioState` fallback), Hold, safe call recording (just-in-time mic permission), Add Call
  9. **Contact Details** — hero card, Call/Message/Favorite/Share quick actions, copyable phone, recent history with that contact, system contact edit, block/unblock
  10. **Search Interface** — dedicated animated search across contacts, call history, T9 digits, and direct-dial
- **Interactions & Animations**: Spring press feedback, haptic feedback, long-press contextual glass action menus, `AnimatedContent` tab transitions, `animateItem()` list transitions, swipe-to-call, and edge-to-edge predictive back support.
- **Native Android Calling**: `InCallService`, `TelecomManager`, `RoleManager`, native API 31+ `Notification.CallStyle` with API 26–30 `RemoteViews` fallback, and `WindowManager` floating call banner.

## Architecture

```
app/src/main/java/com/my/dialer/
├── DialerApplication.kt
├── DialerAppActivity.kt
├── IncomingCallActivity.kt
├── data/
│   ├── DialerModels.kt
│   ├── DialerFormatter.kt          # Pure Kotlin formatting, validation, T9 search
│   ├── DialerPreferences.kt        # Reactive SharedPreferences + StateFlow
│   ├── DialerRepository.kt         # Coroutine ContentResolver queries
│   └── ImageLoader.kt              # Bounded LruCache async bitmap decoder
├── telecom/
│   ├── DialerInCallService.kt      # StateFlow call state, DTMF, CallEndpoint routing
│   ├── CallNotificationManager.kt  # API 31+ CallStyle & legacy RemoteViews
│   ├── FloatingCallPopupManager.kt # WindowManager banner overlay
│   ├── CallReminderScheduler.kt    # AlarmManager callback reminders
│   ├── CallRecorder.kt             # Safe MediaRecorder wrapper
│   ├── CustomRingtonePlayer.kt     # MediaPlayer + Ringtone fallback
│   ├── CallPresentationCoordinator.kt
│   ├── PopupActionAnimationController.kt
│   ├── CallMotionTokens.kt
│   ├── CallActionReceiver.kt
│   └── TelecomHelper.kt
└── ui/
    ├── theme/ (DialerTheme.kt, GlassStyles.kt)
    ├── components/ (GlassComponents.kt, ContextMenus.kt)
    ├── viewmodel/DialerViewModel.kt
    └── screens/ (MainDialerScaffold, Favorites, Recents, Contacts, Keypad, Settings, Search, ContactDetails, CallScreen)
```

## Dependency Matrix

| Component | Version |
| --- | --- |
| Gradle Wrapper | `9.5.0` |
| Android Gradle Plugin | `9.3.1` (built-in Kotlin) |
| Kotlin Compose Compiler | `2.4.21` |
| `compileSdk` / `targetSdk` / `minSdk` | `37` / `35` / `26` |
| Compose BOM | `2026.09.00` (Compose `1.12.1`, Material 3 `1.4.0`) |
| Haze (`haze`, `haze-blur`, `haze-blur-materials`, `haze-glass`) | `2.2.0` |
| `androidx.activity:activity-compose` | `1.13.0` |
| `androidx.core:core-ktx` | `1.19.1` |
| `androidx.lifecycle:*` | `2.11.1` |
| `kotlinx-coroutines-android` | `1.10.2` |

## Build & Verify

```bash
chmod +x ./gradlew
./gradlew clean test lint assembleRelease
```

### Release Signing (Optional CI Secrets)
By default, builds without signing secrets output an **unsigned** release APK. Never commit keystores or passwords. To produce a signed release APK in GitHub Actions, configure these repository secrets:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

## Documentation & Reports
- [BUG_REPORT.md](BUG_REPORT.md) — Phase 1 audit of the uploaded project
- [GEMINI_REVIEW.md](GEMINI_REVIEW.md) — Phase 8 static analysis, Lint & QA review
- [FINAL_REPORT.md](FINAL_REPORT.md) — Phase 10 build, test, and APK verification summary

## License
MIT — see [LICENSE](LICENSE).
