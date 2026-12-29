# M.A.R.K — Android

Native Android app (Java, no external libraries) for M.A.R.K — Stark Hub.

- Package: `com.danilo.starkgamehub` · version 18.0 (versionCode 18)
- minSdk 26 (Android 8) · targetSdk 34 (Android 14)

See the [main README](../README.md) for features, how GameHub automatic
launching works, privacy and limitations.

## Universal emulator catalog (v17)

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

## Console mode + calm loading screen (v17, rebuilt v18/v19)

- **Console mode (home screen):** round button → *"Modo console (tela
  inicial)"* ("Console mode (home screen)") makes M.A.R.K the home
  screen — Home opens the grid (no splash replay), Back at the grid
  root doesn't exit, and the round button gains *"Todos os apps"*
  ("All apps") for the rest of the phone. Turning it on goes through
  Android's own confirmation (`RoleManager` `ROLE_HOME`, default-apps
  screen as fallback); installing/updating never changes the home
  screen by itself, and the state shown is detected for real in the
  system. Unchecking the same option (always visible while on) opens
  the system screen to pick another home app; the dialog also gives
  the manual Samsung/stock-Android path. In console mode, GameHub
  games open from inside GameHub (with an on-screen notice), since
  their shortcut isn't on M.A.R.K's grid.
- **Calm loading screen (rebuilt in v18):** during the automatic
  GameHub opening, an opaque, non-focusable
  `TYPE_ACCESSIBILITY_OVERLAY` window covers the whole route —
  black-and-white artwork breathing, reactor pulsing,
  *"Abrindo {jogo}…"* ("Opening {game}…") — while the automation
  clicks underneath (fallback gestures make the window non-touchable
  only for the gesture's instant). The window is the **real screen
  size** (not `MATCH_PARENT`) and refits on rotation, with geometry
  from `LoadingLayout` (overscan backdrop, whole uncropped artwork,
  centered art+text group). Tapping Play is not assumed success:
  `GameEntryDetector` **verifies entry** (foreground package, Play
  button/GameHub UI still visible, sparse full-screen surface,
  sustained signal, and the opened-game signature saved with the
  teach data), taps Play again if still in GameHub, and otherwise
  explains what was missing with a *"Fechar"* ("Close") button.
  Long-press or Back cancels. **v19** fixes knowing when to leave:
  nodes under the opaque overlay can be invisible/empty and
  GameHub's tree can stay behind the game, so entry detection now
  combines window bounds/title/events, visible nodes only, an
  in-memory frame probe (no image saved or sent), the teach/manual
  signature, and a timed exit when no strong contrary signal
  (visible, dense Play/GameHub UI) remains.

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
- `src/com/danilo/starkgamehub/GameHubAutoService.java` — accessibility: home screen shortcut → Play in GameHub (inside GameHub in console mode)
- `src/com/danilo/starkgamehub/LoadingView.java` + `LoadingLayout.java` + `GameEntryDetector.java` — calm loading screen over the automatic GameHub opening
- `src/com/danilo/starkgamehub/SplashView.java` — animated diagonal-doors splash screen
- `src/com/danilo/starkgamehub/BackgroundView.java` — background skins
- `src/com/danilo/starkgamehub/Item.java` — library item
- `res/` — splash screen artwork, arc reactor icon, service configuration
