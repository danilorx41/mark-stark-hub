# M.A.R.K — Android

Native Android app (Java, no external libraries) for M.A.R.K — Stark Hub.

- Package: `com.danilo.starkgamehub` · version 15.0 (versionCode 15)
- minSdk 26 (Android 8) · targetSdk 34 (Android 14)

See the [main README](../README.md) for features, how GameHub automatic
launching works, privacy and limitations.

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
- `src/com/danilo/starkgamehub/GameHubAutoService.java` — accessibility: home screen shortcut → Play in GameHub
- `src/com/danilo/starkgamehub/SplashView.java` — animated diagonal-doors splash screen
- `src/com/danilo/starkgamehub/BackgroundView.java` — background skins
- `src/com/danilo/starkgamehub/Item.java` — library item
- `res/` — splash screen artwork, arc reactor icon, service configuration
