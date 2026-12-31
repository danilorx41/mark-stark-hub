# M.A.R.K — PC (Windows)

Desktop version of M.A.R.K — Stark Hub, built with Electron. Recommended:
the **installer** (`M.A.R.K-Setup.exe`) — assisted setup, per user, desktop
and Start Menu shortcuts, uninstaller, every DLL in place. A single-file
portable executable (`M.A.R.K.exe`) is also available.

- Version 1.4.0 · Electron 33

See the [main README](../README.md) for features, privacy and limitations.

## Installer and DLLs (v1.3.0)

A friend's PC reported a missing DLL with the portable build, so M.A.R.K now
ships a proper installer. Checking the real imports of the executable and of
every bundled DLL: M.A.R.K only imports guaranteed Windows 10/11 system DLLs
plus its own Electron DLLs (`d3dcompiler_47.dll`, `ffmpeg.dll`, `libEGL.dll`,
`libGLESv2.dll`, `vk_swiftshader.dll`, `vulkan-1.dll`) — it does not import
the Visual C++ runtime. The portable single file extracts those DLLs to a
temporary folder on every launch, which antivirus/temp-folder policies can
block; the installer keeps them permanently in the install folder.

- `M.A.R.K-Setup.exe` — assisted NSIS installer, installs per user into
  `%LOCALAPPDATA%\Programs\M.A.R.K` with no admin rights, creates desktop
  and Start Menu shortcuts and an uninstaller (Settings → Apps). Updating
  over an existing install keeps your library and settings; uninstalling
  removes only program files and shortcuts, never your data in AppData.
- If the Microsoft Visual C++ v14 runtime (`vcruntime140.dll` /
  `msvcp140.dll`, which many games and emulators need) is missing, the
  installer offers to download the official **Microsoft Visual C++
  Redistributable x64** straight from Microsoft
  (`https://aka.ms/vc14/vc_redist.x64.exe`) and run it — Windows may ask for
  admin approval for that part only. Declining or being offline never blocks
  M.A.R.K itself. The redistributable is not bundled because Microsoft's
  license only allows redistribution by licensed Visual Studio users;
  downloading it from the official source during setup is the right, legal
  path. No DLLs from loose-DLL sites, ever.
- `M.A.R.K.exe` — the portable single file, still available for whoever
  prefers it. If it ever complains about a missing DLL on your PC, use the
  installer.
- Installed, data lives in AppData; portable, in `M.A.R.K-dados` next to the
  `.exe`. Installing over a portable copy migrates that folder's data into
  AppData once, without deleting the original. Console mode registers the
  real installed executable for start-with-Windows.

## Universal emulator catalog (v1.4.0)

21 systems, driven by one data table in `catalog.js` (shared between the
main process and the interface): PSP, PS2, **PS3**, PS1, Nintendo 3DS,
Nintendo DS, Nintendo 64, SNES, NES, Game Boy Advance, Game Boy Color,
Game Boy, GameCube, Wii, Mega Drive/Genesis, Sega 32X, Master System,
Sega Saturn and Dreamcast. Each entry carries the system's extensions,
identifying folder names, Libretro cover folder and a suggested emulator
(PPSSPP, Vita3K, PCSX2, RPCS3, DuckStation, Azahar, melonDS, RMG,
Snes9x, Mesen, mGBA, Dolphin, Eden, BlastEm, ares, Flycast) — guidance only; you choose the
actual `.exe` once per system. The complete list of accepted
emulators, Android and PC, is in
[docs/emulators.md](../docs/emulators.md).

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
flags: Dolphin gets `-b -e <file>`; a Vita `.psvita` file becomes
`Vita3K -r <title ID>`; RPCS3 and Eden get the game path. A `.pkg` is
decided by folder (`ps3/` → PS3, `psvita/` → PS Vita, loose → your
choice in the preview); keys/firmware files and folders never enter. Covers come from Libretro (`Named_Boxarts`, local
index cache, tolerant title matching); Steam games keep their official
cover art. Filters are built from the systems present in the library.
Old data keeps working: a hand-written system matching the catalog
(including "Switch" and "PS Vita") becomes its `systemId`. M.A.R.K
provides no ROMs, BIOS, keys or firmware.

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
npm run dist:installer                      # builds dist/M.A.R.K-Setup.exe
npm run dist:portable                       # builds dist/M.A.R.K.exe
bash build/build-windows.sh                 # Linux, no Wine: installer + portable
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
- `build/installer.nsi` — assisted NSIS installer (per user, shortcuts,
  uninstaller, Microsoft runtime check); `build/installer.nsh` — the same
  runtime check for electron-builder's own NSIS target;
  `build/build-windows.sh` — full Windows build on Linux without Wine
