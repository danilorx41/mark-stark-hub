# M.A.R.K — PC (Windows)

Desktop version of M.A.R.K — Stark Hub, built with Electron. A single-file
portable executable: click and it opens, no installation.

- Version 1.2.0 · Electron 33

See the [main README](../README.md) for features, privacy and limitations.

## Universal emulator catalog (v1.2.0)

19 systems, driven by one data table in `catalog.js` (shared between the
main process and the interface): PSP, PS2, **PS3**, PS1, Nintendo 3DS,
Nintendo DS, Nintendo 64, SNES, NES, Game Boy Advance, Game Boy Color,
Game Boy, GameCube, Wii, Mega Drive/Genesis, Sega 32X, Master System,
Sega Saturn and Dreamcast. Each entry carries the system's extensions,
identifying folder names, Libretro cover folder and a suggested emulator
(PPSSPP, PCSX2, RPCS3, DuckStation, Azahar, melonDS, RMG, Snes9x, Mesen,
mGBA, Dolphin, BlastEm, ares, Flycast) — guidance only; you choose the
actual `.exe` once per system.

`detect.js` (pure logic, no Electron, testable outside the app) scans the
chosen folder and subfolders: a unique extension decides alone; a shared
extension (`.iso`, `.bin`, `.cue`, `.chd`, `.zip`…) is decided by the
folder name closest to the file; ambiguous with no clue goes to your
choice in the preview before anything is saved, and any game can be
fixed manually (right-click → system). An extracted PS3 game folder
(`PS3_GAME/USRDIR/EBOOT.BIN`) becomes a single card. BIOS files,
companion tracks and the `.bin` next to a same-named `.cue` never enter
the grid.

Launching passes the game as a plain argument, with only known, reliable
flags: Dolphin gets `-b -e <file>`; RPCS3 gets the game folder /
`EBOOT.BIN` / `.iso`. Covers come from Libretro (`Named_Boxarts`, local
index cache, tolerant title matching); Steam games keep their official
cover art. Filters are built from the systems present in the library.
Old data keeps working: a hand-written system matching the catalog
becomes its `systemId`; one that doesn't (e.g. Switch) stays in the grid
but doesn't join new scans. M.A.R.K provides no ROMs, BIOS or keys.

## Console mode (v1.2.0)

Round button → *"Modo console: desligado (ligar)"* ("Console mode:
off (turn on)") turns M.A.R.K into a mini console: **full screen** +
**start with Windows** (registered with the portable executable's
real path via `PORTABLE_EXECUTABLE_FILE`, never the temporary
extracted copy; with no trustworthy path it warns instead of
registering a wrong one). Opening with the mode on starts straight
in the full-screen grid, and coming back from a game returns to it
without replaying the splash animation. It is not a locked kiosk:
**Esc or F11 leaves full screen** (without closing the app or
turning the mode off; F11 goes back), and **Alt+F4** or round button
→ *"Fechar o M.A.R.K"* ("Close M.A.R.K") closes the app. Unchecking
the same option (*"✓ Modo console: ligado (desmarcar)"*) removes
M.A.R.K from Windows startup, leaves full screen and returns to a
normal window.

## Running and building

Prerequisite: Node.js.

```bash
npm install
npm start                                   # development
npx electron-builder --win portable --x64   # builds dist/M.A.R.K.exe
```

The `.exe` ships without a commercial signature, so SmartScreen warns you on
first launch: **More info → Run anyway**.

## Code

- `main.js` — window, local data, Steam detection, emulators, Libretro covers
- `catalog.js` — universal system catalog (shared main + renderer)
- `detect.js` — ROM/folder detection and cover matching (pure logic)
- `preload.js` — secure bridge between the window and the main process
- `renderer/` — cover art grid and animated splash screen
- `assets/` — splash screen artwork and arc reactor icon
- `afterPack.js` — applies the icon to the executable during the build
