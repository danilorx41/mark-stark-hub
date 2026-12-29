# M.A.R.K — Android

Native Android app (Java, no external libraries) for M.A.R.K — Stark Hub.

- Package: `com.danilo.starkgamehub` · Mark 24 (versionCode 24)
- minSdk 26 (Android 8) · targetSdk 34 (Android 14)

See the [main README](../README.md) for features, how GameHub automatic
launching works, privacy and limitations.

## Universal emulator catalog (v20)

20 systems, driven by one data table in `Catalog.java`: PSP, PS2, PS1,
Nintendo 3DS, Nintendo DS, Game Boy Advance, Game Boy Color, Game Boy,
SNES, NES, Nintendo 64, GameCube, Wii, Nintendo Switch,
Mega Drive/Genesis, Sega 32X,
Master System, Sega Saturn and Sega Dreamcast. Each entry carries the
system's unique extensions, identifying folder names, known emulators
(package + launch mode), RetroArch core and Libretro cover folder — a
new system is one entry, with no code scattered across the app.

Detection when scanning a folder: a unique extension decides alone; a
shared extension (`.iso`, `.bin`, `.zip`, `.chd`…) is decided by the
folder name closest to the file; ambiguous with no clue asks once per
folder, and any game can be fixed manually (long-press → system).
Launching prefers the dedicated emulator (PPSSPP, Vita3K by title ID,
ARMSX2/NetherSX2,
DuckStation/ePSXe, Azahar, melonDS/DraStic, My Boy!/Pizza Boy,
Snes9x EX+, NES.emu, M64Plus FZ, Dolphin, Eden, MD.emu, Yaba Sanshiro 2,
Flycast), then RetroArch with the right core, then a message saying
what to install.

Honest limits: **PS3 does not run on Android** (a PS3 folder only
produces an explanation; on PC it is RPCS3); **PS Vita games must be
installed inside Vita3K first** — a `.psvita` title-ID file launches
the installed game, a bare `.vpk`/`.pkg` opens Vita3K to install it;
**Nintendo Switch is heavy on a phone** (Eden, keys/firmware from your
own Switch, light games only on an S20 FE); **PS2/GameCube/Wii have
no RetroArch fallback** on Android (no reliable ARM core); **32X is
RetroArch + PicoDrive only**. M.A.R.K provides no ROMs, BIOS, keys or
firmware.

## Console mode + calm loading screen (v17, rebuilt v18/v19/v20, simplified v21, hardened v22)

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
  (visible, dense Play/GameHub UI) remains. **v20** fixes leaving at
  the wrong moment: the hidden GameHub details screen could score as
  "game running" in under a second, so confirmation now needs a
  minimum coverage time per kind of proof, sustained checks, and a
  signature that only counts/saves with discriminating evidence; a
  visible Play button holds the timed exit, the screen still leaves
  on its own without a strong contrary signal (about 13–20 s), and
  the failure screen has a *"Copiar diagnóstico"* (Copy diagnostic)
  button with the conclusion at the top.
  **v21 simplifies it to the user's design:** the calm screen covers
  only the shortcut/launcher scramble and fades out the instant
  GameHub enters the foreground, while automation continues behind
  it until Play; no entry verification and no hanging, with a short
  failure timeout (Close/Copy diagnostic) if GameHub never enters.
  **v22 hardens that exit** with simple redundant signals — GameHub
  window-state event, a 400 ms periodic foreground check, and the
  shortcut chain — and the diagnostic names the signal that fired.
  It also fixes v21 traps found by audit: the failure screen staying
  stuck after GameHub entered, background content events dropping
  the screen early, and covering an already-open GameHub when
  connecting late; a 35 s absolute cap means it never stays stuck.
- **Return ball (v21):** a small discreet ball over the Android
  game/emulator/GameHub session opened from M.A.R.K. Tap returns
  straight to the grid without killing the game; long-press hides
  it until the next opening; drag moves it to another corner. It
  never shows on the home screen, system UI or other apps
  (since Mark 24 it stays visible on the grid during an active
  portable session, as the escape),
  works in console mode too, and can be turned off in Settings
  (*"Bolinha de retorno no jogo"*, on by default). Same
  accessibility service, no new permission. Since v22, long-pressing
  it also disarms the portable console session (the escape hatch).
- **Portable console mode (v22; hardened in v23; continuous
  session in Mark 24):** opening an Android game/app (or an
  emulator ROM / GameHub game) from M.A.R.K arms a session;
  leaving the game to the Android home screen brings the M.A.R.K
  grid forward (no recents, game kept in the background), and the
  session stays active on the grid: pressing Home there brings
  the grid back again, repeatedly, until the explicit escape
  (long-press the ball on the grid, *"Sair do modo console
  portátil"* in the menu/Settings, or turning the switch off).
  Giving up on one launcher arrival starts a cooldown instead of
  disarming.
  Android does not allow silently swapping the default launcher, so
  this never becomes the default launcher — the accessibility
  service only intercepts the arrival at the launcher during the
  armed session. Switching to another app or opening recents does
  not pull back (leaving recents to the home screen still
  intercepts), a forgotten session expires after 6 hours, and
  long-pressing the return ball disarms it. On by default; Settings
  → *"Modo console portátil ao abrir jogo"* ("Portable console mode
  when opening a game"). v23: the real foreground package does not
  need to equal the armed package (splash/fork/emulator), the
  return tries up to six spaced routes (visible overlay + direct,
  `PendingIntent` background-launch opt-in, task reorder, recents
  card, repeats) against silent background-launch blocking, the
  session survives a service restart, and the copyable diagnostic
  logs every route tried.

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
- `src/com/danilo/starkgamehub/ReturnBallPolicy.java` — pure rule for when the return ball may show
- `src/com/danilo/starkgamehub/PortableConsolePolicy.java` — pure rule for the portable console session (arm, intercept the launcher, continuous session on the grid, escape/cooldown)
- `src/com/danilo/starkgamehub/SplashView.java` — animated diagonal-doors splash screen
- `src/com/danilo/starkgamehub/BackgroundView.java` — background skins
- `src/com/danilo/starkgamehub/Item.java` — library item
- `res/` — splash screen artwork, arc reactor icon, service configuration
