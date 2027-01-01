# Emulators accepted by M.A.R.K

This is the complete list of emulators and PC-game launchers that
M.A.R.K recognizes or accepts, taken from the app catalogs
(`android/src/com/danilo/starkgamehub/Catalog.java` and `pc/catalog.js`).
If a name is not here, M.A.R.K does not specifically recognize it —
although both versions still let you point a system at an emulator of
your own choice (see "Any other emulator" below).

M.A.R.K provides **no ROMs, BIOS files, keys or firmware**, and it does
not download or install emulators by itself. Since Mark 35 the
console folder menu links each console to its recommended emulator
on the Play Store or the project's official page (see "Installing
from the folder menu" below); you confirm the install there, bring
your own games, and M.A.R.K organizes the library and launches each
game in the emulator you have.

> **⚠ Required on Android: allow restricted settings and enable
> accessibility, or M.A.R.K will not work properly.** Automatic
> GameHub launching, aGBA / Retro Gameboy entry and the automatic
> return to the grid depend on M.A.R.K's accessibility service.
> Do this in order: **Settings → Apps → M.A.R.K → ⋮ → Allow
> restricted settings**, then **Accessibility → Installed apps →
> "Abertura automática do M.A.R.K" (M.A.R.K automatic launching) →
> turn on**. Without it, games can stop on the emulator/GameHub
> screen and will not return to the grid by themselves.

## Android (Mark 35) — 20 systems

Launching prefers a **dedicated emulator** for the system when one is
installed, then **RetroArch** with the listed core, then a message
saying what to install. RetroArch itself is recognized in its three
Android packages: RetroArch, RetroArch 64 and RetroArch 32.

"Also recognized by name" means M.A.R.K matches an unlisted fork or
variant when its app label or package name contains that keyword, and
launches it the same way as the listed emulator. It is a heuristic,
not a guarantee that every fork works.

| System | Dedicated emulators recognized | Also recognized by name (heuristic) | RetroArch core (fallback) |
|---|---|---|---|
| PSP | PPSSPP, PPSSPP Gold, PPSSPP Legacy | `ppsspp` | PPSSPP (`ppsspp`) |
| PS Vita | Vita3K, EmuCoreV (Vita3K fork) | `vita3k`, `emucorev` | — none |
| PS2 | AetherSX2 / NetherSX2, NetherSX2, NetherSX2 (Turnip), AetherSX2 (custom), ARMSX2 (including its debug build), Play!, DamonPS2 | `armsx2`, `aethersx2`, `nethersx2`, `damonps2`, `pcsx2` | — none (RetroArch's PS2 core is x86_64-only) |
| PS1 | DuckStation, ePSXe | `duckstation`, `epsxe`, `fpse` (FPse) | PCSX ReARMed (`pcsx_rearmed`) |
| Nintendo 3DS | Azahar, Lime3DS, Citra, Citra MMJ, Mandarine | `azahar`, `citra`, `lime3ds`, `mandarine`, `borked3ds`, `panda3ds` | Citra (`citra`) |
| Nintendo DS | melonDS, DraStic | `melonds`, `drastic` | melonDS DS (`melondsds`) |
| Game Boy Advance | aGBA (free, unofficial mGBA port — preferred), My Boy!, My Boy! Free, Pizza Boy GBA Pro, Pizza Boy GBA, GBA.emu, GBA Emulator: Retro Gameboy (free, with ads/in-app purchases) | `dev.neofodere`, `agba`, `pizzaboygba`, `gba.emu`, `myboy`, `my boy`, `retro gameboy`, `gba.game.emulator` | mGBA (`mgba`) |
| Game Boy Color | aGBA (free, unofficial mGBA port — preferred), My OldBoy!, My OldBoy! Free, Pizza Boy GBC, GBC.emu, GBA Emulator: Retro Gameboy (free, with ads/in-app purchases) | `dev.neofodere`, `agba`, `myoldboy`, `oldboy`, `gbc.emu`, `retro gameboy`, `gba.game.emulator` | Gambatte (`gambatte`) |
| Game Boy | aGBA (free, unofficial mGBA port — preferred), My OldBoy!, My OldBoy! Free, Pizza Boy GBC, GBC.emu, GBA Emulator: Retro Gameboy (free, with ads/in-app purchases) | `dev.neofodere`, `agba`, `myoldboy`, `oldboy`, `gbc.emu`, `retro gameboy`, `gba.game.emulator` | Gambatte (`gambatte`) |
| SNES | Snes9x EX+ | `snes9x` | Snes9x (`snes9x`) |
| NES | NES.emu | `nes.emu`, `nesemu` | FCEUmm (`fceumm`) |
| Nintendo 64 | **M64Plus FZ (free — recommended, direct launch)**, Mupen64Plus AE | `mupen64`, `m64plus` | Mupen64Plus-Next (`mupen64plus_next`) |
| GameCube | Dolphin, Dolphin MMJR, Dolphin MMJR2 | `dolphin` | — none |
| Wii | Dolphin, Dolphin MMJR, Dolphin MMJR2 | `dolphin` | — none |
| Nintendo Switch | Eden, Eden Nightly, Eden Extended, Eden Legacy, Sudachi, Yuzu | `eden`, `sudachi`, `yuzu`, `citron` | — none |
| Mega Drive / Genesis | MD.emu | `md.emu`, `mdemu` | Genesis Plus GX (`genesis_plus_gx`) |
| Sega 32X | — none confirmed | — | **PicoDrive only** (`picodrive`) |
| Master System | MD.emu | `md.emu`, `mdemu` | Genesis Plus GX (`genesis_plus_gx`) |
| Sega Saturn | Yaba Sanshiro 2 Pro, Yaba Sanshiro 2 | `yabasanshiro`, `yabause`, `saturn.emu` | YabaSanshiro (`yabasanshiro`) |
| Sega Dreamcast | Flycast, Redream | `flycast`, `redream` | Flycast (`flycast`) |

Notes:

- **PS3 is not an Android system in M.A.R.K.** A PS3 folder on the
  phone only produces an explanation and does not enter the library;
  PS3 is PC-only, through RPCS3 (below).
- **PS Vita** games must already be installed inside Vita3K (with
  firmware from your own Vita). M.A.R.K launches the installed game by
  title ID, read from a `.psvita` file, the file name or the folder;
  a bare `.vpk`/`.pkg` opens Vita3K so you can install it there first.
- **Nintendo Switch** is heavy on a phone: Eden and its relatives need
  keys/firmware from your own Switch, and only light games have a
  chance on a mid-range phone.
- **aGBA** is the recommended free option for GBA, GBC and GB
  since Mark 28: an unofficial, free and open-source Android port
  of mGBA by neofodere/FODSOFT
  ([source](https://github.com/neofodere/agba),
  [download](https://fodsoft.itch.io/agba); not affiliated with or
  endorsed by the mGBA project or Nintendo). When installed it is
  the preferred automatic choice for those systems. Its game
  activity is not exported to other apps in the current source,
  so M.A.R.K tries that direct route first and otherwise opens
  aGBA's library and taps the already-imported game for you —
  point aGBA at your ROM folder once (Settings → ROM folders).
  Since Mark 30 its library search tries cleaned queries in
  sequence (for example "emerald", never "emerald4"), clears a
  fruitless search back to the full list, and leaving a game to
  aGBA's library returns to the M.A.R.K grid.
- **GBA Emulator: Retro Gameboy** (Metaverse Labs) is another free
  option for GBA, GBC and GB, with ads and in-app purchases
  (accepted since Mark 26). It ignores the ROM intent and opens on its home
  screen, so since Mark 27 M.A.R.K's accessibility automation
  finds the game already imported in its library by name, taps it
  and taps Play/Resume/Continue if shown — never ads, purchases or
  subscription offers. The game must be imported in that emulator
  first (open it once and scan/import the ROM folder); if it is
  not, M.A.R.K says so instead of pretending it launched.
- **Nintendo 64:** the recommended free emulator is **M64Plus FZ**
  (free on Google Play, optional donations/Pro extras aside). It is
  first in the catalog and M.A.R.K launches the ROM directly in it
  (file-view intent), like PPSSPP/PS2 — no library tapping needed.
  Mupen64Plus AE is also recognized, and RetroArch with the
  Mupen64Plus-Next core is the fallback.
- **32X** has no dedicated Android emulator in the catalog; the route
  is RetroArch with the PicoDrive core.
- If the RetroArch core for a system is not downloaded yet, M.A.R.K
  warns with the exact core name instead of leaving you on a black
  screen.

### Installing from the folder menu (Mark 35)

Every console card in the folder menu shows whether an emulator for
that console is installed (*"✓ <name>"*) or not (*"Sem emulador
ainda"*). Since Mark 39 the folder menu only shows consoles you
have games for; to install an emulator for a console with no games
yet, open the "Emuladores" screen (round button or ⚙ Settings →
"Biblioteca") and tap "⬇ Instalar emulador de um console", which
lists every console. The
**"⬇ Instalar emulador"** button on a card with no emulator opens
the recommended free emulator's Play Store listing — or its
official page where there is no Play Store listing: aGBA
([fodsoft.itch.io/agba](https://fodsoft.itch.io/agba)), Vita3K
([vita3k.org/download](https://vita3k.org/download)) and Eden
([eden-emu.dev](https://eden-emu.dev/)). Long-pressing a card, the
**"Emuladores"** button on a card that already has one, or the chip
inside a console folder lists every installable option for that
console with the recommended free one starred; tapping an installed
one makes it the default (switching), and **"⬇ Instalar"** on a
missing one opens its store/official page. Paid (PPSSPP Gold,
ePSXe, NES.emu, MD.emu) and ad-supported (DamonPS2, GBA Emulator:
Retro Gameboy) options are labeled as such. Recommended free
emulator per console: PPSSPP (PSP), Vita3K (PS Vita), ARMSX2 (PS2),
DuckStation (PS1), Azahar (3DS), melonDS (DS), aGBA (GBA/GBC/GB),
Snes9x EX+ (SNES), RetroArch + FCEUmm (NES), M64Plus FZ (N64),
Dolphin (GameCube/Wii), Eden (Switch), RetroArch + Genesis Plus GX
(Mega Drive/Master System), RetroArch + PicoDrive (32X), Yaba
Sanshiro 2 (Saturn), Flycast (Dreamcast). M.A.R.K never installs
anything by itself and never links APK download sites; the card
state refreshes when you return from the store.

### PC-game launchers on Android

PC games on the phone are launched through one of these host apps,
which M.A.R.K detects automatically:

| Launcher | How M.A.R.K launches the game |
|---|---|
| GameHub (official, GameSir/XiaoJi) | Taps the home-screen shortcut GameHub created for the game, then taps Play inside GameHub (accessibility automation) |
| GameHub Lite | Direct launch intent (`gamehub.lite.LAUNCH_GAME`) with the Steam/local game ID |
| GameNative | Direct launch intent (`app.gamenative.LAUNCH_GAME`) with the Steam AppID; Steam games only |

A variant whose label or package name contains `gamehub`, `gamenative`
or `egggame` is also picked up by heuristic and treated as the
official GameHub route.

## PC / Windows (v1.4.0) — 21 systems

On PC, M.A.R.K does not hardcode which emulator you must use: for each
system it **suggests** the emulator below, but you choose the actual
`.exe` once per system (or on a game's first launch), and any
emulator executable you pick is accepted. The game file is passed as
a plain argument, with only two known special cases: Dolphin gets
`-b -e <file>`, and a PS Vita `.psvita` file becomes
`Vita3K -r <title ID>`.

| System | Suggested emulator |
|---|---|
| PSP | PPSSPP |
| PS2 | PCSX2 |
| PS3 | RPCS3 |
| PS Vita | Vita3K |
| PS1 | DuckStation |
| Nintendo 3DS | Azahar |
| Nintendo DS | melonDS |
| Nintendo 64 | RMG |
| SNES | Snes9x |
| NES | Mesen |
| Game Boy Advance | mGBA |
| Game Boy Color | mGBA |
| Game Boy | mGBA |
| GameCube | Dolphin |
| Wii | Dolphin |
| Nintendo Switch | Eden |
| Mega Drive / Genesis | BlastEm |
| Sega 32X | ares |
| Master System | ares |
| Sega Saturn | ares |
| Sega Dreamcast | Flycast, Redream |

Notes:

- **PS3 is PC-only**, through RPCS3: extracted game folders
  (`PS3_GAME/USRDIR/EBOOT.BIN`), `.iso` and `.pkg` are accepted.
- A `.pkg` is decided by folder: `ps3/` means PS3, `psvita/` means
  PS Vita, and a loose one asks you in the preview. A PS Vita `.pkg`
  without a title ID is installed manually inside Vita3K.
- Nintendo Switch on PC also needs keys/firmware from your own
  Switch; M.A.R.K never provides them.

## Any other emulator

- **Android:** an emulator that is not listed can still be added
  manually — you pick the app, the system and the launch mode — so a
  new fork is never a dead end. You can also pin a different emulator
  for one specific game.
- **PC:** any `.exe` you choose for a system is accepted, whether or
  not it is the suggested one. If it needs special command-line flags
  beyond the Dolphin and Vita3K cases above, M.A.R.K cannot add them,
  so prefer an emulator that opens a game file passed as a plain
  argument.


## Multi-part games (Mark 33)

Dreamcast games split across files — a `.gdi` plus track
`.bin`/`.raw` files — and multi-disc sets (Disc/CD/Part 1/2/3) are
grouped into a single library entry, like in Redream. M.A.R.K
launches disc 1 through the `.gdi`/`.cue` entry file; long-press a
multi-disc game and choose "Escolher disco…" to start another disc.
Grouping never deletes or moves your files.
