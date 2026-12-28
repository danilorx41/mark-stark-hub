# M.A.R.K — Stark Hub

**A personal game hub for Android and PC: all your games in a single grid of cover art, and one tap (or click) launches the game directly.**

No ads, no account, no telemetry. Your data stays on your device.

<p align="center">
  <img src="docs/images/splash.png" alt="M.A.R.K splash screen: diagonal doors opening over a black-and-white Superior Iron Man, with STARK HUB at the top" width="300">
  <img src="docs/images/library.png" alt="M.A.R.K cover art grid" width="420">
</p>

## What it is

M.A.R.K started out as a game hub for the phone — originally called *Stark Game Hub* — and later gained a PC version. The idea is simple: instead of hunting for a game across emulators, launchers and the home screen, you open M.A.R.K, see the grid of cover art and tap the game. It launches. Directly.

- 📱 **Android** (`android/`) — a native Java app with no external libraries. It brings together installed apps, emulator games (PSP, PS2 and 3DS) and PC games from GameHub.
- 🖥️ **PC / Windows** (`pc/`) — a portable Electron app. It brings together Steam games, any `.exe`/shortcut and emulators with their ROMs.

Both look the same: a dark gray theme, a cover art grid filling the screen, a **small round button in the bottom corner** that opens every setting, short menus and the same animated splash screen.

## The splash screen

Every time M.A.R.K opens, two diagonal graphite panels — split by a slanted seam with a small arc reactor in the center — slide apart like a **door opening**, revealing Superior Iron Man in **black and white** with a slow zoom and **STARK HUB** coming in at the top. It lasts about 3 seconds; tapping/clicking makes the animation **fade out** for anyone in a hurry to play. On Android, it doesn't appear when you return from a game — only when you actually open the app.

The icon is a **white arc reactor on black**, matching the splash screen.

## How it came to be (the story)

M.A.R.K was built in a single day, iterating version after version based on real use on the phone:

1. **The initial problem:** PC games played through GameHub showed up on the phone's home screen as shortcuts, but **didn't show up** when trying to add them to the hub — because they aren't regular apps, they're shortcuts created by another app, and the official GameHub doesn't hand its shortcuts over to other apps.
2. **Emulators first:** the games inside PPSSPP, the PS2 emulators and Azahar/Citra joined the grid and started launching directly in the emulator, without opening the emulator first. Broad emulator recognition (including ARMSX2 and Azahar), cover art downloaded from the internet and no BIOS file pretending to be a game.
3. **Attempts to open GameHub from the inside:** registering the game by name alone (cover art and ID fetched automatically from Steam), accessibility automation searching for the game in the GameHub library, a "teach" mode where you tap the path once, speed-ups… It worked "20% of the time".
4. **The discovery:** the shortcut GameHub itself creates on the home screen already launches the game — the launcher is what executes the shortcut, just like a manual tap. So M.A.R.K started going to the home screen, tapping the game's shortcut and, when GameHub opens on the game's page, **tapping Play by itself**. The full chain: **shortcut → GameHub → Play → game running**. That's when it worked.
5. **Trimming down:** the menus were cut back to what actually works — long-pressing a PC game shows only 7 options, and the round button went from 17 down to 9 grouped options.
6. **Identity:** the app became **M.A.R.K**, gained the diagonal-doors splash screen with Superior Iron Man in black and white and the arc reactor icon.
7. **PC:** the same experience was brought to Windows, detecting installed Steam games with their official cover art.

## Features — Android

- **Cover art grid**, dark and simple, with nothing but the games on screen; works in portrait and in **landscape** (3 columns upright, 5–6 sideways).
- **Settings button** in the bottom corner: search, show/filter, add, cover art, emulators, automatic launching and settings — 9 grouped options.
- **GameHub games by name alone:** one field, one button. The game joins the grid right away; its cover art and Steam AppID are fetched automatically in the background.
- **Launch a GameHub game directly:** via the **home screen shortcut + automatic tap on Play** (official GameHub), or via a direct intent (GameHub Lite and GameNative, which accept launching a game from another app).
- **Teach a shortcut:** if the shortcut isn't found automatically, long-press the game → *"Ensinar atalho da tela inicial"* ("Teach home screen shortcut") and tap the shortcut once; M.A.R.K memorizes the path (including swiping to another page, the app drawer and folders) and repeats it later.
- **PSP / PS2 / 3DS emulators:** point it at your ROM folder and the games join the grid, launching directly in the emulator. Recognized:
  - **PSP:** PPSSPP, PPSSPP Gold/Legacy, RetroArch
  - **PS2:** AetherSX2, NetherSX2 and variants, ARMSX2, Play!, DamonPS2, RetroArch
  - **3DS:** Azahar, Lime3DS, Citra, Citra MMJ, Mandarine, RetroArch
  - Plus detection by name/package and a **manual emulator** option (any app) for future emulators. BIOS files never enter as games.
- **Cover art from the internet:** one tap downloads cover art for every game missing it — PSP/PS2/3DS from Libretro's public repository, PC from Steam — with progress, cancel and a report of titles not found. Manually chosen cover art is never overwritten.
- **Restore original cover art:** per game or for all of them at once; restored cover art won't download again over your choice.
- **Favorites, recents, search and filters** (all / favorites / recents / PSP / PS2 / 3DS / PC / apps / shortcuts).
- **Installed apps** can join the grid too.
- **Trimmed menus:** long-pressing a game shows only what's needed — *"Abrir"* (Open), *"Favoritar"* (Favorite), *"Renomear"* (Rename), *"Trocar capa"* (Change cover art), *"Voltar capa original"* (Restore original cover art), *"Remover do Hub"* (Remove from Hub) (and *"Ensinar atalho"* — Teach shortcut — on GameHub games).

### Background skins (Android)

The grid background has hand-drawn dark skins, several of them animated, under *round button → "Configurações" (Settings) → "Skin do fundo" (Background skin)*:

![Background skins: Grafite, Névoa, Partículas, Grade and Aurora escura](docs/images/skins.png)

- **Grafite** (Graphite) — solid dark gray, the default
- **Névoa** (Fog) *(animated)* — soft patches of fog drifting by
- **Partículas** (Particles) *(animated)* — tiny points of light floating around
- **Grade** (Grid) *(animated)* — a fine HUD-style grid
- **Aurora escura** (Dark aurora) *(animated)* — soft aurora bands over the graphite
- **Imagem própria** (Your own image) — one of your photos as the background
- **Imagem própria + partículas** (Your own image + particles) — your photo with the particles on top

## Features — PC (Windows)

- **The same animated splash screen** with the diagonal doors and the same dark cover art grid, with a settings button and a short right-click menu.
- **Automatic Steam:** detects installed games (Windows registry + Steam library files), you check the ones you want and they join with Steam's **official cover art**, launching through the `steam://` protocol. No login, no touching your account.
- **Any game:** add an `.exe` or a shortcut; the initial cover art is the executable's icon, and you can change the cover art or restore the original.
- **Emulators and ROMs:** register each system's emulator (PCSX2, PPSSPP, Azahar…) and point it at the ROM folder; every ROM becomes a card and launches directly in the emulator. BIOS files are ignored.
- **Favorites, recents, search and filters** (all / favorites / recents / Steam / PC / emulators).
- **Portable:** a single `.exe`, click and it opens, no installation. Data lives in a folder next to the executable (or in AppData, if it can't write there).

## How it works under the hood

### Android

- **Native Java, no external libraries.** Permissions: `QUERY_ALL_PACKAGES` (to list the device's apps — the list is only read on the device), `INTERNET` and `ACCESS_NETWORK_STATE` (only to download cover art and search for games on Steam, when you ask). ROM folders come in through the system picker, with no broad storage permission. It is not a home screen (launcher) — it's a regular app.
- **GameHub automatic launching** uses its own **accessibility service** (*"Abertura automática do M.A.R.K"* — "M.A.R.K automatic launching"), which you enable once in Android settings. It **only acts during the launch you requested** and **only on the home screen and in GameHub**: it goes to the home screen, taps the game's shortcut, waits for the Play button to appear in GameHub and taps it. It never taps purchases, logins, ads or settings, doesn't read other apps and doesn't send anything off the phone. If something fails, a **local diagnostic** (round button → *"Configurações"* (Settings) → *"Diagnóstico da abertura"* (Launch diagnostic)) shows where the launch stopped, with the timing of each step, so you can copy it and send it to whoever is helping you.
- **Local data:** library, favorites, downloaded cover art, taught shortcuts and skins stay in the app's storage. Nothing leaves the device except the cover art/Steam searches you trigger.

### PC

- **Electron**, native window. Steam detection only reads local files from the Steam installation (registry, `libraryfolders.vdf` and `appmanifest_*.acf`). Internet is only used to download Steam's official cover art.
- **Local data:** a JSON file with the library, next to the portable `.exe` or in AppData. No account, no telemetry, no ads.

## How to install

> The binaries (APK and EXE) don't live in this repository — they're published as *releases* when available. You can also build from source, as below.

- **Android:** download the APK from the release and install it. Since it's an app from outside the Play Store, Android/Play Protect may warn you — tap **Install anyway**. To launch GameHub games directly, enable *"Abertura automática do M.A.R.K"* (M.A.R.K automatic launching) when the app guides you (Settings → Accessibility → Installed apps → M.A.R.K → Turn on; on Samsung devices, you may need to *Allow restricted settings* in the app info first). And create each game's shortcut in GameHub once (*Add to desktop*), if it isn't on the home screen yet.
- **Windows:** download `M.A.R.K.exe` from the release and double-click it — nothing gets installed. Since the executable has no commercial signature, SmartScreen will probably warn you on first launch: **More info → Run anyway**.

## How to build

### Android (`android/`)

No Gradle: `javac → d8 → aapt2 → zipalign → apksigner`, via `build.sh`.

Prerequisites: JDK 17 and the Android SDK with `build-tools 34.0.0` and `platform android-34`. You need **your own signing key** (the author's key is not in this repository — and should never be in any repository):

```bash
keytool -genkeypair -keystore mark.keystore -alias mark \
  -keyalg RSA -keysize 2048 -validity 10000

export MARK_KEYSTORE=/path/to/mark.keystore
export MARK_KS_PASS='your-password'
cd android && ./build.sh   # builds android/build/M.A.R.K.apk
```

Keep your key safe: future updates need the same signature to install over the old version without uninstalling. Android 8 (API 26) or newer.

### PC (`pc/`)

Prerequisite: Node.js.

```bash
cd pc
npm install
npm start                                   # runs in development mode
npx electron-builder --win portable --x64   # builds the portable .exe in pc/dist/
```

## Honest limitations

- It's a **personal project**, built for one specific phone and one specific PC and tested on them. On other devices/launchers, the shortcut automation may need the *"Ensinar atalho"* (Teach shortcut) option — and may break if GameHub changes its interface.
- The game's shortcut needs to exist on the home screen for the main route to work in the official GameHub; without a shortcut, M.A.R.K tries a fallback route inside GameHub, which is less reliable.
- The PC version was built and tested in a development environment; Steam detection, `.exe` icons and launching games/emulators depend on real Windows and may vary.
- Cover art from the internet depends on Libretro's public repositories and Steam's CDN; not every game has cover art there.
- The splash screen artwork is a fan tribute, cropped from a comic book cover; the rights to the artwork and characters belong to their respective owners. This project is not affiliated with Marvel, Valve/Steam, GameSir/GameHub or the emulators mentioned.
- ROMs, games and accounts are yours: M.A.R.K only organizes and launches what's already on your device/PC. It doesn't download games.

## Privacy

- No ads, no account, no telemetry, no tracking.
- Library, favorites, cover art, taught shortcuts and diagnostics stay **only on your device/PC**.
- The internet is only used when you ask: downloading cover art and searching for games on Steam.
- The Android accessibility service only acts during the game launch you requested, only on the home screen and in GameHub, and can be turned off at any time in Android settings.

## Repository structure

```
├── android/   # Android app (native Java) — src/, res/, AndroidManifest.xml, build.sh
├── pc/        # PC app (Electron) — main.js, preload.js, renderer/, assets/
├── docs/      # images for this page
├── LICENSE    # MIT
└── README.md  # you are here
```

## License

[MIT](LICENSE) © 2026 Danilo. Use it, modify it and share it — just keep the copyright notice.
