# AndToys

**AndToys** is a **100% Pure Java** Android counterpart to **Wintoys** — featuring a system-wide top-center **Dynamic Island** overlay.

## Signature Dynamic Island UX
- **Top-center Dynamic Island**: Floats cleanly at the top center of your Android screen via `SYSTEM_ALERT_WINDOW`, displaying live `RAM%` and `BAT%`.
- **Tap the Dynamic Island**: Expands/collapses the full 6-section Wintoys-style Android control center directly beneath the island.
- **Tap the Red Circle (`#FF3B30`) on the Dynamic Island**: Immediately closes the Dynamic Island overlay and stops the service cleanly.

## Features (All 6 Wintoys Sections)
1. **Home** — Live RAM, Internal Storage, Battery level/temperature/health, CPU cores, Android version, device model, and uptime.
2. **Apps** — Browse user-installed apps, launch them directly, or jump to App Info / Uninstall.
3. **Services** — Quick management for Running/Background apps, Battery Optimization (Doze), Accessibility Services, and Notification Listeners.
4. **Boost** — Inspect Window/Transition/Animator animation scales, trigger runtime memory trim, and jump to Battery Saver & Developer Options.
5. **Health** — Thermal status monitor (`PowerManager`), Battery health diagnostics, app cache cleaner, and Storage Manager.
6. **Tweaks** — Direct controls for Display & Dark Theme, Private DNS & Network, Privacy & Permissions, and System Tweaks.

## Build
Open in Android Studio (JDK 17, Android SDK 34) or build via Gradle:
```bash
gradle assembleDebug
```
GitHub Actions automatically builds `AndToys-debug-apk` on every push to `main`.

## Companion Project
Looking for Linux? Check out **LinToys** (Pure C + GTK3 & Qt6).

## License
MIT
