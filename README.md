# D Launcher (`com.dlauncher.tv`) — v2

An ultra-fast, ad-free Android 10 TV Box Launcher built with **Kotlin**, **Jetpack Compose**, and **Material 3** with flagship frosted glass craftsmanship:

### What's New in v2
- **Fixed Long-Press Context Menu** — D-Pad (`DPAD_CENTER`, `ENTER`, `NUMPAD_ENTER`) uses an explicit 550ms coroutine timer / `isLongPress` flag that consumes repeated `ACTION_DOWN` and trailing `ACTION_UP` events so apps never launch accidentally when opening the menu. The frosted `AppContextMenuModal` immediately locks focus (`FocusRequester`) on the first item (`Open in Corner PiP`) with a 260ms open-release guard.
- **Real App Corner PiP (ADB Freeform Multi-Window)** — Launches *real installed Android apps* (YouTube, SmartTube, VLC, browsers, etc.) in a 16:9 corner window over the wallpaper via `am start -n <pkg>/<cls> --windowingMode 5 --bounds L T R B` (reads real `wm size` with overscan-safe margins, supports `S` ~30% / `M` ~38% / `L` ~45% sizes and all 4 corners). Includes a compact **PiP Quick Controls Pill** on Home (Move Corner, Resize, Expand Fullscreen, Native PiP, Close). WebView player is kept strictly as an optional secondary fallback under Power Hub.
- **Google "Pin Live Score"-Style Floating Pills** — `LiveScoreRepository` fetches real live cricket matches from ESPN's public JSON scorepanel endpoint (zero API key, offline caching, 30s auto-refresh paused in background). Pick/search live or upcoming matches and pin frosted white/dark rounded pills with overlapping `#16A34A` `Live` badges, team flags, bold scores/overs, and match status lines.
- **Real Android `AppWidgetHost` Support** — Tap **+ Add Widget** on Home to bind and pin real widgets from installed Android apps (Clock, Weather, Google Sports, Music, Calendar, etc.) inside rounded frosted glass containers with resize (`Compact / Medium / Wide`) and remove controls.
- **Flagship Frosted Glass UI & Control Center** — Soft-blurred Android 10-compatible ambient wallpaper backdrop, centered floating phone-style bottom dock with squircle icons, category pills in Apps Drawer (`All`, `Favorites`, `TV`, `Mobile`), grouped One UI/iOS-style cards & toggle switches in Power Hub & Settings, and a **Quick Settings / Control Center Overlay** (swipe down or click the top-right status pill) with a Brightness/Dim slider and quick tiles.

### Core Features (Retained from v1)
- **Built-in Local ADB Power Hub** (`dev.mobile:dadb:1.2.10` on `127.0.0.1:5555`) — Boost RAM, Trim Cache, Dexopt, Safe Debloater (`Safe / Caution / Protected`), Restore History, Stock Launcher Takeover wizard, Animation Scales (`0.0x / 0.5x / 1.0x`), Force Landscape, Sleep Timer, Saved Macros, Mini Terminal, APK Sideloader, and Power Menu.
- **Zero-Install Phone QR Companion Server** (`org.nanohttpd:nanohttpd:2.3.1` on port `8080`) — Dark offline web remote for D-Pad/media keys, text injection, URL push, Family Notice Board, APK/wallpaper uploads, Boost RAM, and live TV screenshots.
- **Virtual Mouse Cursor** — Long-press `MENU` on the TV remote to control an on-screen pointer with the D-Pad.
- **Idle Auto-Wallpaper Return** — Configurable `30s / 1m / 2m / 5m / 10m / Off` timeout smoothly fades back to Home.

## First-Time Android 10 Local ADB Setup (`adb tcpip 5555`)

1. Open **Settings → Device Preferences → About** and tap **Build** 7 times to enable Developer Options.
2. Open **Developer Options** and turn on **USB Debugging** (and **Network Debugging** if available).
3. From a PC or phone on the same Wi-Fi/USB, run:
   ```bash
   adb connect <TV_BOX_IP>:5555   # skip if connected via USB
   adb tcpip 5555
   ```
4. Open **D Launcher → Power Hub → Reconnect** (`127.0.0.1:5555`) and approve the **"Allow USB debugging?"** prompt on your TV.

## TV Remote Shortcuts

| Key | Action |
|---|---|
| **Long-press OK** (on app icon) | Focus-locked Smart Context Menu (`Open in Corner PiP` first) |
| **Long-press Menu** | Toggle **Virtual Mouse Cursor** (D-Pad move, OK click, Back exit) |
| **Red Button** | Boost RAM & Trim Cache |
| **Green Button** | Open Apps Drawer |
| **Yellow Button** | Toggle Quick Settings Control Center |
| **Blue Button** | Open Local ADB Power Hub |

## Building from Source

```bash
chmod +x gradlew
./gradlew assembleDebug
```

GitHub Actions (`.github/workflows/build.yml`) builds and uploads `D-Launcher-debug.apk` on every push to `main` (and `D-Launcher-release.apk` on `v*` tags).
