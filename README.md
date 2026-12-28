# D Launcher (`com.dlauncher.tv`)

An ultra-fast, ad-free Android 10 TV Box Launcher built with **Kotlin**, **Jetpack Compose**, and **Material 3** featuring:

- **Ambient OLED Wallpaper Home** — Time-of-day gradient or custom/slideshow wallpapers, burn-in pixel shift, Hero Clock (12h/24h), live RAM / Storage / Network / IP / ADB health pill, customizable Pinned Apps Dock, and Quick Action Bar.
- **Live Browser Widgets & Widget Gallery** — Family Notice Board, System Gauges, World Clock, Cricket Live Score preset, and custom mobile-UA `WebView` widgets with configurable auto-refresh (`30s / 1m / 5m / Manual`) and automatic background pause to save RAM.
- **Corner PiP Windowing** — Persistent movable/resizable WebView corner player (auto-mute, snap to any corner, S/M/L resize, fullscreen expand) plus ADB Freeform Multi-Window (`--windowingMode 5`) launcher support.
- **Built-in Local ADB Power Hub** — Pure-Kotlin `dadb` client connecting to `127.0.0.1:5555` with automatic RSA keypair storage and reconnect:
  - One-tap **Boost RAM**, **Trim Cache**, and **Dexopt** optimize
  - **Safe Debloater** (`Safe / Caution / Protected` badges, `--user 0` disable/uninstall, critical system packages locked) + **Restore History**
  - **Stock Launcher Takeover** wizard with safety confirmation
  - **Animation Scales** (`0.0x / 0.5x / 1.0x`), **Freeform Unlock**, **Force Landscape**, **Sleep Timer**, **Saved Macros**, **Mini Terminal**, **APK Sideloader**, and **Power Menu** (Sleep / Reboot / Recovery)
- **Zero-Install Phone QR Companion Server** — Embedded NanoHTTPD server on port `8080` serving an offline dark mobile web remote (zero external CDNs): D-Pad/media keys, text injection, push URL to Widget/PiP, update Family Notice, upload `.apk` or wallpaper image, Boost RAM, and live TV screenshot via ADB.
- **Smart Apps Drawer & Virtual Mouse** — Discovers both TV Leanback apps and hidden mobile/phone APKs, long-press OK context menu, plus a D-Pad-controlled on-screen mouse cursor.
- **Idle Auto-Wallpaper Return** — Configurable `30s / 1m / 2m / 5m / 10m / Off` idle timeout fades smoothly back to Home while keeping PiP and widgets running.

## First-Time Android 10 Local ADB Setup (`adb tcpip 5555`)

Android 10 TV boxes require enabling TCP/IP ADB once after reboot (some TV box firmware persists it across reboots):

1. Open **Settings → Device Preferences → About** and tap **Build** 7 times to unlock Developer Options.
2. Open **Developer Options** and turn on **USB Debugging** (and **Network Debugging** if your box shows it).
3. From a PC or phone (via Termux/Bugjaeger) connected to the same Wi-Fi or USB, run:
   ```bash
   adb connect <TV_BOX_IP>:5555   # skip if connected via USB
   adb tcpip 5555
   ```
4. Open **D Launcher → Power Hub → Reconnect** (`127.0.0.1:5555`).
5. When the **"Allow USB debugging?"** dialog appears on your TV, check **Always allow** and tap **OK**.
6. The ADB status dot on the Home health pill turns **Green**.

> Tip: You can also keep D Launcher working seamlessly as a Home launcher without ADB — Local ADB only unlocks Boost, Debloat, Freeform, Animation Tweaks, Power Menu, Screenshots, and Remote Text/Key injection.

## TV Remote Shortcuts

| Key | Action |
|---|---|
| **Long-press OK** (on app card) | Smart Context Menu (Dock Pin, Favorite, Freeform, Force Stop, Hide, Uninstall) |
| **Long-press Menu** | Toggle **Virtual Mouse Cursor** (D-Pad moves, OK clicks, Back exits) |
| **Red Button** | Boost RAM & Trim Cache |
| **Green Button** | Open Apps Drawer |
| **Yellow Button** | Toggle Corner PiP Player |
| **Blue Button** | Open Local ADB Power Hub |

## Building from Source

Requires **JDK 17** and **Android SDK Platform 34**.

```bash
chmod +x gradlew
./gradlew assembleDebug
```

The output APK is located at:
`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions (`.github/workflows/build.yml`) automatically builds and uploads `D-Launcher-debug.apk` on every push to `main` (and `D-Launcher-release.apk` on `v*` tags).
