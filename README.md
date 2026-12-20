<p align="center">
  <img src="docs/screenshots/icon.png" width="112" alt="WDGTS icon">
</p>

<h1 align="center">WDGTS</h1>

<p align="center">
  Home-screen widgets and Quick Settings tiles for Android, drawn in code in a Material 3 Expressive, poster-style language.
</p>

<p align="center">
  <img src="docs/screenshots/screenshot-1.png" width="30%" alt="Home screen with the HUD and widgets">
  <img src="docs/screenshots/screenshot-2.png" width="30%" alt="App home">
  <img src="docs/screenshots/screenshot-3.png" width="30%" alt="Widget poster screen">
</p>

<details>
<summary>More screenshots</summary>
<p>
  <img src="docs/screenshots/screenshot-4.png" width="30%" alt="Variants panel">
  <img src="docs/screenshots/screenshot-5.png" width="30%" alt="Widget strip">
</p>
</details>

## What it is

WDGTS started as a set of KWGT designs and grew into a standalone app. Every widget is drawn at runtime
(no preset packs, no launcher plugins needed), uses variable-font axes to fit its text, follows the system colours,
and comes in more than one variant. Each widget has its own poster screen in the app with a live preview, a settings
sheet and a variants panel.

## Widgets

| Widget | Variants | Default size |
|---|---|---|
| **HUD** | the Nothing-clockface text widget: date, weather, music, football and more ([details](docs/HUD.md)) | 4×2 |
| **HUD remote** | a grid of tool tiles (compass, timer, flashlight and more) in the Quick Settings look | 4×1, resizable |
| **Kanji** | Kanji, Kanji · Giant, Kanji examples | 2×2 |
| **Streaks** | one tile per tracked streak | 2×2 |
| **Panchang** | Panchang, Panchang · Editorial | 2×2 |
| **Countdown** | Swiss, Shape, Giant | 2×2 |
| **Music** | Depth, Frame, Round | 2×2 |
| **Team match** | next fixture and score | 2×2 |
| **Formula 1** | next race and results | 2×2 |
| **Wikipedia** | Wikipedia, Wikipedia text | 2×2 |
| **Breathe** | guided breathing | 2×2 |

All widgets resize horizontally and vertically (minimum 110 dp, the HUD from 250 dp wide).

### Quick Settings tiles

Barometer, Coin flip, Compass, Dice, Do not disturb, Flashlight, Level, Light, Park here, Pomodoro, Ringer, Speed,
Stopwatch and Timer.

## Requirements

- Android 13 or newer (`minSdk 33`, for themed app icons and system dynamic colours); built against Android 16 (`targetSdk 36`)
- A launcher that supports resizable widgets

### Optional extras

Everything works without these; each one only unlocks more.

| Extra | Unlocks |
|---|---|
| Smartspacer | live targets (calendar, weather, flights, and so on) in the HUD |
| Notification access | the music widgets and the HUD's message and media lines |
| Health Connect | step counts, including from the widget's background refresh |
| Calendar, location, activity recognition | the HUD's agenda, weather and steps; Panchang and Park here |
| Shizuku / Usage Access | planned: refresh only while the home screen is showing |

## Install

1. Download the latest APK from [Releases](../../releases).
2. Open it and allow installs from your browser or file manager if asked.
3. Open WDGTS and follow the short onboarding, then add widgets from the launcher's widget picker.

Every release APK is signed with the same private key and `versionCode` follows the CI run number, so each new APK
installs over the previous one without uninstalling.

## Build

You need JDK 17 and Gradle 9.6.0 (the CI uses the same).

```
gradle :app:assembleDebug
```

A local `assembleRelease` works without any key (it is signed with your debug key); pass `KEYSTORE_FILE`,
`KEYSTORE_PASSWORD` and `KEY_ALIAS` (and `KEY_PASSWORD` if it differs) as environment variables or gradle properties to
sign with your own.

Fonts are not committed. CI downloads Google Sans Flex (`assets/fonts/display.ttf`) and Roboto Flex
(`assets/fonts/roboto_flex.ttf`) if they are missing, and the HUD looks for any file in `assets/fonts` whose name
contains "geist" and "mono". Without them the widgets fall back to the system sans. The Smartspacer client needs
Kotlin 2.4.0.

### Signing

Release builds read a private keystore from CI secrets, so the key is never in the repository:

| Secret | Holds |
|---|---|
| `KEYSTORE_BASE64` | the keystore file, base64-encoded |
| `KEYSTORE_PASSWORD` | the store password |
| `KEY_ALIAS` | the key alias |
| `KEY_PASSWORD` | the key password |

The workflow decodes the keystore at build time and Gradle reads the values from the environment. Builds without the
secrets (forks, pull requests) fall back to the Android debug key. Pushing a tag that starts with `v` builds the release
APK and attaches it to a GitHub release.

To make a key: `keytool -genkeypair -v -keystore wdgts-release.p12 -storetype PKCS12 -alias wdgts -keyalg RSA -keysize 4096 -validity 36500`,
then `base64 -w0 wdgts-release.p12` for the `KEYSTORE_BASE64` secret. Keep a backup of the file somewhere safe: a lost
key means users must uninstall to update.

## Design

- **Material 3 Expressive**: shape morphing, expressive type, springy motion; widgets draw their own shapes (`M3Shapes`).
- **One size per data class**: every widget uses one text size per kind of data (number, label, caption). Fit is solved with
  variable-font axes (width, weight, optical size), never by shrinking text.
- **Poster screens**: each widget is introduced by a full-bleed screen with a huge title, a gradient and the widget overlapping it.
- **Themed**: dynamic colours, light and dark, and a monochrome layer for themed app icons.

## Roadmap

- Round HUD, a circular variant, together with an exploration of Remote Compose for lower-power, always-live widgets
- An optional "home screen only" refresh gate

## Project layout

```
app/src/main/java/com/wdgts/
  core/       drawing, fonts, palettes, shapes, preferences
  ui/         the app's own screens (home, onboarding, previews)
  widgets/    Kanji, Streaks, Panchang, Countdown, Breathe
  hud/        the HUD, its engine, tool tiles
  music/      the music widgets and media listener
  sports/ f1/ wiki/   data-backed widgets
```

## License

GPL-3.0, see [LICENSE](LICENSE).

## Credits

Geist Mono, Google Sans Flex and Roboto Flex (SIL OFL), Google Material icons (Apache 2.0), Smartspacer SDK by
Kieron Quinn (Apache 2.0), Open-Meteo, ESPN and Wikipedia for data.

The single-colour club crests come from [football-crests-mono](https://github.com/11dot04/football-crests-mono), whose artwork is
from [football-logos.cc](https://football-logos.cc) (credit and link asked for). Club crests are trademarks of their owners.
