# AndToys

**AndToys** is a **100% Pure Java** Android counterpart to **Wintoys** — featuring a system-wide top-center **Dynamic Island** overlay.

## Signature Dynamic Island UX
- **Top-center Dynamic Island**: Floats cleanly at the top center of your Android screen via `SYSTEM_ALERT_WINDOW`, displaying live `RAM%` and `BAT%`.
- **Tap the Dynamic Island**: Expands/collapses the full 6-section Wintoys-style Android control center directly beneath the island.
- **Tap the Red Circle (`#FF3B30`) on the Dynamic Island**: Immediately closes the Dynamic Island overlay and stops the service cleanly.

## Full Wintoys Feature Parity (All 6 Sections)
1. **Home** — Dynamic **Performance & Health Score (0–100)**, live RAM/Storage/Battery (temp, voltage, health), Network type, SoC/Hardware, CPU cores, Android version, and uptime.
2. **Apps** — Switch between **User Apps** and **System / Bloatware Apps**, launch apps, open App Info, or **Uninstall** directly.
3. **Services** — Manage Running & Background Apps, Battery Optimization (Doze), Usage Access, Accessibility Services, and Notification Listeners.
4. **Boost** — Inspect Window/Transition/Animator animation scales, Low RAM state, Battery Saver status, trigger runtime Memory Trim, and open Developer Options.
5. **Health** — Thermal & Battery Voltage/Health diagnostics, Network status, App Cache Cleaner, Storage Manager, and **System Update Check**.
6. **Tweaks** — Display & Screen Timeout/Auto-Rotate status, Private DNS (DoT), Privacy Dashboard, and **Configuration Profile Export / Inspect**.
7. **Editor** — Built-in text file editor (Open / Edit / Save).
8. **Media & YouTube** — Device media volume controls (`AudioManager`: Vol-, Vol+, Mute) + **YouTube ANDROID InnerTube Client Emulator** (`YouTubeClientHelper.java`) to **Watch Video** or **Play Audio Only** directly via `MediaPlayer`.
9. **Games** — Built-in mini-games: **Tic-Tac-Toe (XOX vs CPU)**, **Number Guess (1–100)**, and **Reaction Speed Test**.

## Build
Open in Android Studio (JDK 17, Android SDK 34) or build via Gradle:
```bash
gradle assembleDebug
```
GitHub Actions automatically builds `AndToys-debug-apk` on every push to `main`.

## Companion Project
Looking for Linux? Check out **LinToys** (Pure C + GTK3 & Qt6): https://github.com/arcakdenizmete/LinToys

## License
MIT
