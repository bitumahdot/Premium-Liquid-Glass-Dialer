# Premium Liquid Glass Dialer

A modern, native Android Dialer (`com.my.dialer`) redesigned with **Jetpack Compose**, **Material 3**, and **Haze 2.2.0** (`chrisbanes/haze`) Liquid Glass visual effects — preserving real Android Telecom calling, call history, contacts, favorites, default dialer role, floating incoming call popup, custom ringtones, and call wallpapers.

> **Status:** Initial source import completed from `Dialer-h6e7qn.zip`. Full migration to Jetpack Compose + Haze Liquid Glass is in progress. See [BUG_REPORT.md](BUG_REPORT.md) for the Phase 1 audit.

## Tech Stack
- Kotlin (AGP 9.3.1 built-in Kotlin, Kotlin Compose Compiler 2.4.21)
- Jetpack Compose & Material 3 (Compose BOM `2026.09.00`)
- [chrisbanes/haze](https://github.com/chrisbanes/haze) `2.2.0` (`haze`, `haze-blur`, `haze-blur-materials`, `haze-glass`, `haze-glass-material3`)
- Kotlin Coroutines & `StateFlow`
- Native Android Telecom (`InCallService`, `TelecomManager`, `RoleManager`, `Notification.CallStyle`)
- `minSdk 26` · `targetSdk 35` · `compileSdk 37`

## License
MIT — see [LICENSE](LICENSE).
