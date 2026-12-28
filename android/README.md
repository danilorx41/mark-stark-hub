# M.A.R.K — Android

Native Android app (Java, no external libraries) for M.A.R.K — Stark Hub.

- Package: `com.danilo.starkgamehub` · version 16.0 (versionCode 16)
- minSdk 26 (Android 8) · targetSdk 34 (Android 14)

See the [main README](../README.md) for features, how GameHub automatic
launching works, privacy and limitations.

## Universal emulator catalog (v16)

18 systems, driven by one data table in `Catalog.java`: PSP, PS2, PS1,
Nintendo 3DS, Nintendo DS, Game Boy Advance, Game Boy Color, Game Boy,
SNES, NES, Nintendo 64, GameCube, Wii, Mega Drive/Genesis, Sega 32X,
Master System, Sega Saturn and Sega Dreamcast. Each entry carries the
system's unique extensions, identifying folder names, known emulators
(package + launch mode), RetroArch core and Libretro cover folder — a
new system is one entry, with no code scattered across the app.

Detection when scanning a folder: a unique extension decides alone; a
shared extension (`.iso`, `.bin`, `.zip`, `.chd`…) is decided by the
folder name closest to the file; ambiguous with no clue asks once per
folder, and any game can be fixed manually (long-press → system).
Launching prefers the dedicated emulator (PPSSPP, ARMSX2/NetherSX2,
DuckStation/ePSXe, Azahar, melonDS/DraStic, My Boy!/Pizza Boy,
Snes9x EX+, NES.emu, M64Plus FZ, Dolphin, MD.emu, Yaba Sanshiro 2,
Flycast), then RetroArch with the right core, then a message saying
what to install.

Honest limits: **PS3 does not run on Android** (a PS3 folder only
produces an explanation); **PS2/GameCube/Wii have no RetroArch
fallback** on Android (no reliable ARM core); **32X is RetroArch +
PicoDrive only**. M.A.R.K provides no ROMs, BIOS or keys.

## Building

JDK 17 + Android SDK (`build-tools 34.0.0`, `platform android-34`) and **your
own** keystore (never commit a key or a password):

```bash
keytool -genkeypair -keystore mark.keystore -alias mark \
  -keyalg RSA -keysize 2048 -validity 10000
export MARK_KEYSTORE=/path/to/mark.keystore
export MARK_KS_PASS='your-password'
./build.sh   # builds build/M.A.R.K.apk
```

## Code

- `src/com/danilo/starkgamehub/MainActivity.java` — grid, library, menus, launching
- `src/com/danilo/starkgamehub/Catalog.java` — universal system/emulator catalog and detection
- `src/com/danilo/starkgamehub/GameHubAutoService.java` — accessibility: home screen shortcut → Play in GameHub
- `src/com/danilo/starkgamehub/SplashView.java` — animated diagonal-doors splash screen
- `src/com/danilo/starkgamehub/BackgroundView.java` — background skins
- `src/com/danilo/starkgamehub/Item.java` — library item
- `res/` — splash screen artwork, arc reactor icon, service configuration
