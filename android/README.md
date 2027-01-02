# M.A.R.K — Android

Native Android app (Java, no external libraries) for M.A.R.K — Stark Hub.

- Package: `com.danilo.starkgamehub` · Mark 41 (versionCode 41)
- minSdk 26 (Android 8) · targetSdk 34 (Android 14)

See the [main README](../README.md) for features, how GameHub automatic
launching works, privacy and limitations, and
[docs/emulators.md](../docs/emulators.md) for the complete list of
emulators M.A.R.K recognizes or accepts.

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
- **Automatic console mode (Mark 25; session since v22, hardened
  in v23):** opening an Android game/app (or an emulator ROM /
  GameHub game) from M.A.R.K arms a console session by itself —
  no return ball and nothing over the game (the v21–Mark 24 white
  ball was removed in Mark 25 at the user's request). Leaving the
  game to the Android home screen brings the M.A.R.K grid forward
  (no recents, game kept in the background); **reaching the grid
  ends the session and restores normal mode**, so Home already on
  the grid goes to the Android home screen as usual. Android does
  not allow silently swapping the default launcher, so this never
  becomes the default launcher — the accessibility service only
  intercepts the arrival at the launcher during the armed session.
  Switching to another app or opening recents neither pulls back
  nor disarms before the return to the grid (leaving recents to
  the home screen still intercepts), and a forgotten session
  expires after 6 hours. On by default; the real toggle is
  Settings → *"Modo console automático ao abrir jogo"* ("Automatic
  console mode when opening a game"). v23 hardening, kept: the
  real foreground package does not need to equal the armed package
  (splash/fork/emulator), the return tries up to six spaced routes
  (temporary **invisible** 1dp overlay + direct launch,
  `PendingIntent` background-launch opt-in, task reorder, recents
  card, repeats) against silent background-launch blocking, and
  the session survives a service restart. If every route fails, a
  short cooldown (5 s) starts and, if the launcher stays in front,
  the session ends instead of leaving a ghost interception; the
  copyable diagnostic logs every route tried.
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
- `src/com/danilo/starkgamehub/GameHubAutoService.java` — accessibility: home screen shortcut → Play in GameHub (inside GameHub in console mode) + automatic console session
- `src/com/danilo/starkgamehub/LoadingView.java` + `LoadingLayout.java` + `GameEntryDetector.java` — calm loading screen over the automatic GameHub opening
- `src/com/danilo/starkgamehub/PortableConsolePolicy.java` — pure rule for the automatic console session (arm on launch, intercept the launcher, session ends on the grid, short cooldown)
- `src/com/danilo/starkgamehub/SplashView.java` — animated diagonal-doors splash screen
- `src/com/danilo/starkgamehub/BackgroundView.java` — background skins
- `src/com/danilo/starkgamehub/Item.java` — library item
- `res/` — splash screen artwork, arc reactor icon, service configuration


## Mark 27 — Retro Gameboy enters the game

GBA Emulator: Retro Gameboy (free, with ads) ignores the ROM
intent and opens on its home screen (reported on Mark 26). Since
Mark 27, opening a GBA/GBC/GB ROM in it arms M.A.R.K's
accessibility automation: it looks for the game already imported
in that emulator's library by game/file name (region and extension
stripped), taps it, and taps Play/Resume/Continue if one appears.
It uses the library tab, the emulator's own search and scrolling
when the game is not visible, and never taps ads, purchases or
subscription offers. If the game is not imported yet, M.A.R.K says
so and asks you to open the emulator once and scan/import the ROM
folder (Scan Games). The steps are recorded in the copyable launch
diagnostic.

## Mark 31 — near-instant emulator entry and return

Mark 30 was confirmed working on the phone; Mark 31 makes it fast.
The emulator automation now polls immediately when armed and again
the moment the emulator's window event arrives, checks every ~60 ms
while the emulator is opening, and taps the game card as soon as it
appears — no fixed waits on the happy path, and no search when the
game is already visible. After the tap it confirms entry in ~100 ms
cycles and retries a still-listed game after ~1.2 s instead of
~2.5 s. Leaving the game back to the emulator library returns to
the grid after ~180 ms of stability (two quick checks) instead of
600 ms, and the return routes retry sooner. The copyable launch
diagnostic now ends with the measured times (emulator foreground,
game tap, total). The one wait M.A.R.K cannot remove is the
emulator's own startup time.

## Mark 30 — aGBA search and return fixed

Two fixes from real use. The aGBA library search no longer
searches a glued file token such as "emerald4": queries are tried
in sequence with trailing glued digits stripped ("emerald", a
substring of "Pokemon - Emerald Version"), a query that returns
"No games found" falls through to the next one, and when the
queries run out M.A.R.K clears the field and returns to the full
list instead of leaving an empty screen. It never searches when
the game is already visible. And leaving an emulator game back
to that emulator's own library now returns to the M.A.R.K grid,
just like leaving to the Android home screen — no ball, and the
emulator stays open in the background. Home on the grid still
goes to the Android home screen.

## Mark 29 — aGBA library tap fixed

Mark 28 could stop on aGBA's library screen: the automatic
console-mode poll was cancelling the emulator-automation poll on
every cycle, so the armed automation never tapped the game card.
Mark 29 keeps the two polls independent, taps the center-left of
the game card with an accessibility gesture (aGBA's list uses tap
gestures, not click semantics), away from the gear icon, retries
once if the library is still showing, and records the nodes seen
and tap coordinates in the copyable launch diagnostic.

## Mark 28 — aGBA accepted and preferred

[aGBA](https://github.com/neofodere/agba) — an unofficial, free and
open-source Android port of mGBA by neofodere/FODSOFT (download:
https://fodsoft.itch.io/agba; not affiliated with or endorsed by
the mGBA project or Nintendo) — is accepted for GBA, Game Boy
Color and Game Boy, and when installed it is the preferred
automatic choice for those systems. In its current source the
game activity is not exported to other apps, so M.A.R.K first
tries that direct route (game activity + deterministic game ID)
and, when refused, opens aGBA's library and its accessibility
automation taps the already-imported game — the user does not
need to tap inside the emulator. One-time setup: point aGBA at
the ROM folder in its Settings → ROM folders. Retro Gameboy
support from Mark 27 remains.


## Mark 32 — N64 recommendation and restricted-settings warning

**Nintendo 64:** M64Plus FZ is the recommended free emulator. It is
first in the catalog and M.A.R.K launches the ROM directly in it;
Mupen64Plus AE is also recognized and RetroArch +
Mupen64Plus-Next is the fallback.

**⚠ Required: allow restricted settings and enable accessibility,
or M.A.R.K will not work properly.** Automatic GameHub launching,
aGBA / Retro Gameboy entry and the automatic return to the grid
depend on the accessibility service. In order: Settings → Apps →
M.A.R.K → ⋮ → Allow restricted settings; then Accessibility →
Installed apps → "Abertura automática do M.A.R.K" → turn on.
Mark 32 shows this warning at the top of M.A.R.K Settings whenever
the service is off, and when you try a GameHub/aGBA/Retro Gameboy
game without it, instead of stopping halfway on the other app's
screen. Full emulator list: [../docs/emulators.md](../docs/emulators.md).


## Mark 33 — multi-part grouping and console folders

**Dreamcast and multi-disc games are one game.** A `.gdi` with its
track `.bin`/`.raw` files, a `.cue` with its data tracks, and
Disc/CD/Part 1/2/3 sets (`.cdi`, `.iso`, `.chd`, …) now show as a
single cover in the grid, the way Redream presents them. Tapping
launches the right entry — disc 1, preferring `.m3u`/`.gdi`/`.cue`
over track files — and long-press → "Escolher disco…" (Choose
disc) lets you pick another disc. Favorite, recents, cover art,
search and counts belong to the group. Nothing is deleted from the
device; grouping is display-only, and a library built by earlier
versions regroups itself when Mark 33 opens. Track-only files
(`track01.bin`, `track02.raw`) join the game in the same folder
instead of appearing as games.

**Console folders (optional).** Settings → "Separar por console
(pastas)" (Separate by console — folders) replaces the single grid
with large folder cards per console — name, colored badge and game
count — in the spirit of a console home menu, plus Favorites and
Recents when they exist. Tapping a folder shows only that console's
games with a small "‹ Pastas" chip to go back; Back also returns to
the folders. Search still searches everything, and turning the
option off restores the Mark 32 grid exactly.


## Mark 34 — console folder menu, visible by default

Mark 33 hid console folders behind a Settings toggle that defaulted
to off, so the menu never appeared. Mark 34 fixes discoverability:
the first time it opens, console folders are on and the home screen
is the folder menu itself — a horizontal row of large rounded cards
per console, name and game count on each, the selected card bigger
with a highlighted border, sideways scrolling, portrait and
landscape, touch and controller focus. Tapping a console shows only
its games; Back returns to the folder menu.

An always-visible **"▦ Pastas de consoles"** (Console folders)
button sits on the main screen: from the grid it opens the folder
menu, and on the folder menu it reads **"▦ Todos os jogos"** (All
games) and returns to the single grid. Settings →
"Separar por console (pastas)" still toggles the feature, and once
you turn it off it stays off — the one-time Mark 34 intro does not
re-enable it. Search, favorites, recents, Dreamcast multi-part
grouping, near-instant emulator entry, automatic return, the
GameHub loading screen and the restricted-settings warning are
unchanged.

## Mark 35 — install emulators from the console folder menu

Every console card in the folder menu now shows its emulator state
and carries an install button. All 20 catalog consoles appear in the
menu even with zero games, so an emulator can be installed before the
first ROM is added:

- No emulator detected for the console: the card reads
  *"Sem emulador ainda"* (No emulator yet) and the
  **"⬇ Instalar emulador"** (Install emulator) button opens the
  Play Store — or the project's official page where there is no Play
  Store listing (aGBA on itch.io, Vita3K at vita3k.org, Eden at
  eden-emu.dev) — for the recommended free emulator of that console.
- An emulator is installed: the card shows *"✓ <name>"* and an
  **"Emuladores"** (Emulators) button. Long-pressing the card does
  the same. Inside a console folder, a chip at the top right reads
  *"⬇ Instalar emulador"* or *"Emuladores ✓"*.
- The emulator list for a console stars the recommended free option
  (PPSSPP, ARMSX2, DuckStation, Azahar, melonDS, aGBA, Snes9x EX+,
  M64Plus FZ, Dolphin, Flycast, Yaba Sanshiro 2, Vita3K, Eden, or
  RetroArch with the right core where that is the free route), marks
  installed ones with ✓, and tapping an installed one makes it the
  default for that console — that is how you switch. Tapping
  **"⬇ Instalar"** on a missing one opens its Play Store listing or
  official page. Paid and ad-supported options are labeled as such.
- M.A.R.K never installs anything by itself and never links APK
  download sites; you confirm the install in the store/official
  page, and the card state refreshes when you return. Redream is now
  also a recognized dedicated Dreamcast emulator alongside Flycast.

Console folders, Dreamcast multi-part grouping, near-instant entry,
automatic return, the GameHub loading screen and the
restricted-settings warning are unchanged.

## Mark 36 — handheld-console look

A visual redesign, simpler and prettier, in the spirit of a handheld
console home screen (general inspiration only — no copied art, logos
or branding):

- Deep dark background with a soft diagonal gradient, a subtle cool
  glow behind the highlight and a gentle vignette; the existing
  background skins still work over the same base.
- The selected console or game is named large at the top with one
  quiet line under it (game count, emulator state, or "tap to play,
  long-press for options"). A minimal top bar carries only the
  M.A.R.K wordmark, a discreet clock and a small glass search button.
- Console folders are a horizontal row of large rounded cards with a
  gradient color block per console; the selected card is bigger with
  a glowing outline. Emulator install from Mark 35 stays, discreetly:
  an install pill only when no emulator is installed, otherwise a
  small "✓ <emulator>" line that opens the emulator list.
- Inside a console (and in All games / Favorites / Recents / search)
  the grid is spacious — 2–3 columns in portrait, 4–5 in landscape —
  and the cover art is the whole card, with the name over a soft
  shade at the foot and a small system badge. Landscape reads like a
  handheld console.
- Controller/keyboard focus is visible everywhere: glowing outline
  on the focused cover, and folder-row focus updates the selection
  and the big title in place instead of rebuilding the screen (which
  used to drop focus).
- Visual only: grouping, search/favorites/recents, launch speed,
  automatic return, the GameHub loading screen, restricted-settings
  warnings, console mode, covers and the animated opening are
  unchanged.

## Mark 37 — horizontal row layout and new settings

- **Three home layouts**, switched in **⚙ Settings →
  "Personalização"** (Personalization) with a drawn preview of each:
  console folders, cover grid, and the new **Horizontal** row.
  The choice applies immediately and is saved; existing users keep
  the layout they already had (folders on → folders, off → grid).
- **Horizontal row:** large covers in one sideways row. Dragging
  with a finger scrolls and the centered card becomes the
  selection (bigger, glowing outline, name large at the top);
  tapping launches, long-press opens options. With a controller,
  D-pad left/right and the left stick move the selection with
  smooth scrolling that keeps it centered, **A** launches, **B**
  goes back (folder → folders, filter → all games) and **X** opens
  the game's options. Works in portrait and landscape, inside a
  console folder and in All games / Favorites / Recents / search.
- **Settings redesigned:** a discreet **⚙ gear** beside the round
  menu button opens a dark tabbed screen — "Personalização"
  (layout previews, background skins, show names), "Biblioteca"
  (filter, hide emulators, add GameHub game/app/ROM folder, covers,
  emulators), "Abertura" (automatic-launch state, a prominent
  amber warning with the restricted-settings steps when
  accessibility is off, automatic console return switch, launch
  diagnostic) and "Sistema" (console/home mode switch showing the
  real system state, all apps, version). Rounded cards, proper
  switches, short texts; controller focus glows.
- The round-button menu is now a dark rounded panel in the same
  visual language, each option with an icon and a one-line
  explanation, instead of the plain gray list.
- Everything else stays: console folders with emulator install,
  Dreamcast grouping, search/favorites/recents, near-instant
  launch, automatic return, the GameHub loading screen,
  restricted-settings warnings, console mode and the animated
  opening.

## Mark 38 — layout switching moves into Settings

- The **"▦ Pastas de consoles"** / **"▦ Todos os jogos"** pill is
  removed from the main screen; nothing sits over the covers any
  more. Switching between console folders, grid and the horizontal
  row happens only in **⚙ Settings → "Personalização"**, and
  choosing a layout resets to the top level (no open folder, no
  filter, no search) so the new menu opens clean. Back from inside
  a console folder still returns to the folder menu.
- Personalization polished: each layout preview has its own look
  (colored console cards with system tags, a toned cover grid, the
  horizontal row with its glowing selection), the card in use gets
  a filled **"✓ usando"** badge and a soft elevation, a short hint
  says layout switching lives only there, and the settings tabs
  fit better in portrait.
- The cover grid breathes a little more (spacing and bottom
  padding) and game names get cleaner line spacing.
- Everything else stays: horizontal row with controller support,
  console folders with emulator install, Dreamcast grouping,
  search/favorites/recents, near-instant launch, automatic return,
  the GameHub loading screen, restricted-settings warnings,
  console mode and the animated opening.

## Mark 39 — landscape that fits, folders only with games

- Rotating rebuilds the home screen with the new orientation's
  measurements (before, portrait margins survived into landscape
  and cut the cards). Title, subtitle and content get separate
  bands per orientation; folder and horizontal-row cards are sized
  from the real available height, reserving the selected card's
  scale, so nothing is cut off at the top or bottom and the
  ⚙/≡ buttons never cover the row. The selected folder starts
  centered; the sideways grid fits 6 columns with shorter covers
  and enough bottom padding to scroll clear of the buttons.
- The console folder menu only shows consoles with games (plus
  Favorites/Recents when they exist) — no more 0-game folders.
  Installing an emulator for a console with no games yet moved to
  the "Emuladores" screen: "⬇ Instalar emulador de um console"
  lists every console with its emulator state and opens the same
  install list. Long-pressing an existing folder and the chip
  inside a folder still install/switch emulators.
- Everything else stays: layouts in Personalização, controller
  support, Dreamcast grouping, search/favorites/recents,
  near-instant launch, automatic return, the GameHub loading
  screen, restricted-settings warnings, console mode and the
  animated opening.

## Mark 40 — console look, cover-first

- Console folder cards are mosaics of the real cover art already
  in the library (up to four games per console; Favorites and
  Recents use their own games), with a dark veil, only the short
  console name (PSP, PS2, 3DS, GBA…), a small game count and a
  tiny emulator check/install pill. No empty color blocks, no
  cut-off full names. A folder with no cover art at all falls
  back to a dark gradient with the short name.
- Smaller words everywhere: hero title/subtitle, brand, clock,
  chips, folder labels, grid/row game names and system badges.
  Hero subtitles are short (count, system, position).
- The selected console/game cover becomes a dark, blurred
  ambient background behind the cards (downscaled on device from
  the library cover; a custom background image skin still wins).
- Everything else stays: Mark 39 landscape fitting and
  folders-only-with-games, layouts in Personalização, controller
  support, emulator install, Dreamcast grouping,
  search/favorites/recents, near-instant launch, automatic
  return, the GameHub loading screen, restricted-settings
  warnings, console mode and the animated opening.
- A nod to the number: Mark 40 is the XL “Shotgun”, the
  hyper-velocity armor from the House Party Protocol in
  *Iron Man 3* — fitting for a hub built to get into the game
  fast. The homage card lives in ⚙ Settings → “Sistema”
  (System), under “Sobre” (About).

## Mark 41 — Full HD ambient background and armor skins

- The ambient background is no longer a 36px thumbnail stretched
  over the screen: the selected console/game cover is decoded at
  high resolution (capped at ~1920px on the longest side, small
  on-device cache) and drawn sharp behind the cards with a dark
  veil for readability.
- ⚙ Settings → "Personalização" → "Fundo" (Background) chooses
  the background source: **"Ambiente Full HD"** (selected cover,
  default), **"Skin de fábrica"** (built-in skins) or
  **"Imagem própria"** (your own/third-party image from the
  phone, kept up to 1920px). Applies immediately, remembered.
- Two new built-in skins, colors and hand-drawn glow only (no
  third-party art or logos), each with a preview strip:
  **"Homem de Ferro 616"** — deep red and gold with a discreet
  blue-white reactor glow on a dark elegant base; and
  **"Homem de Ferro Superior"** — silver/chrome and black/graphite
  with cold luminous details, premium and dark.
- Everything else stays: Mark 40 cover mosaics and smaller words,
  Mark 39 landscape fitting and folders-only-with-games, layouts,
  controller support, emulator install, Dreamcast grouping,
  search/favorites/recents, near-instant launch, automatic return,
  the GameHub loading screen, restricted-settings warnings,
  console mode, the animated opening and the Mark 40 XL
  "Shotgun" homage card.
