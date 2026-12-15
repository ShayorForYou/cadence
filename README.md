# Cadence

<p align="center">
  <img src="docs/images/store/feature-graphic.png" width="720" alt="Cadence: your OnePlus Buds 4, beautifully in control" />
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/ShayorForYou/cadence?label=release&color=5E9073" /></a>
  <a href="../../actions/workflows/ci.yml"><img alt="CI" src="https://github.com/ShayorForYou/cadence/actions/workflows/ci.yml/badge.svg" /></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-5E9073" />
  <img alt="No internet permission" src="https://img.shields.io/badge/internet-none-5E9073" />
</p>

A calm, private companion app for **OnePlus Buds 4**. Battery, noise control, sound and touch controls in one place, without an account, ads or internet access. Your settings are saved on the earbuds themselves, so they work with any phone.

## Screenshots

<p align="center">
  <img src="docs/images/store/01-home.png" width="190" alt="Everything at a glance: battery for each earbud and the case, and noise control" />
  <img src="docs/images/store/02-sound.png" width="190" alt="Shape your sound: EQ presets, BassWave and listening settings" />
  <img src="docs/images/store/03-fine-tune.png" width="190" alt="Make a preset yours: fine-tune Serenade and compare it with the original by ear" />
  <img src="docs/images/store/04-controls.png" width="190" alt="Every touch, your way: gestures for each earbud" />
</p>
<p align="center">
  <img src="docs/images/store/05-noise-modes.png" width="190" alt="Your noise modes: choose which modes a gesture switches between" />
  <img src="docs/images/store/06-playing.png" width="190" alt="Switch, check and find: audio source, sound check and ring an earbud" />
  <img src="docs/images/store/07-settings.png" width="190" alt="Fine-tune the rest: your earbuds, alert volume, notifications and appearance" />
</p>

## Tested earbuds

| Earbuds | Status | Tested on |
|---|---|---|
| **OnePlus Buds 4** | ✅ **Fully tested** | Every feature below, on real hardware |
| Other OnePlus and OPPO earbuds | ⚪ Not tested | They use a similar protocol, so some features may work, but nothing is promised |

### OnePlus Buds 4, feature by feature

| Feature | Status | Notes |
|---|:---:|---|
| Battery: left, right and case, with charging | ✅ | Live: updates the moment anything changes, and in the notification too if you turn on Live battery. The case only reports while an earbud is in it, so Cadence shows its last reading otherwise, and whether the case is open, closed or empty |
| Noise control: ANC on, Adaptive, Transparency, ANC off | ✅ | Also from the notification. The earbuds only switch mode while you're wearing them |
| EQ presets: Balanced, Serenade, Bass | ✅ | |
| Custom EQ, six bands | ✅ | Saved on the earbuds; locked until you tap Edit |
| Fine-tune a preset | ✅ | Starts your custom EQ from a preset's shape, with a switch to compare against the original by ear |
| BassWave, with depth | ✅ | |
| Touch controls for each earbud | ✅ | Tap, double-tap, triple-tap, slide, touch and hold, and call gestures |
| Switch noise mode: choose the modes | ✅ | All four, or just the ones you pick |
| Switch track on slide | ✅ | |
| Game mode | ✅ | |
| In-ear detection | ✅ | |
| Dual connection | ✅ | Lists both connected devices, live as they join and leave |
| Audio source | ⚠️ | Experimental. Choose which connected device plays; both stay connected, but the earbuds don't always follow a switch |
| Alert volume | ✅ | The earbuds can't report it, so Cadence shows the level you last set |
| Find my earbuds: ring left or right | ✅ | Each earbud rings on its own with Cadence's own sound, at one steady volume. An earbud in the case can't be rung |
| Sound check: a chime in each ear | ✅ | |
| Now playing: artwork, title, play, pause, skip | ✅ | Needs Notification access, which you grant |
| Firmware version | ✅ | |
| High-quality audio (LHDC) | ⚠️ | Works only with phones that support LHDC (OnePlus, OPPO, some Xiaomi). On other phones the earbuds refuse it, and Cadence says so |

## Features

**At a glance**
- Battery for each earbud and the case, with a charging indicator.
- Noise control with one tap: ANC on, Adaptive, Transparency or ANC off.
- A notification when the earbuds connect, with battery for each earbud and the case, four noise control buttons and a button to read the levels again. It stays until you swipe it away, and nothing runs in the background.
- **Live battery**, if you turn it on: the notification follows the levels and noise mode as they change, for as long as the earbuds are connected.
- The case shows whether it's open, closed or empty.
- With dual connection, the audio source card (experimental) shows both connected devices and lets you choose which one plays.

**Sound**
- Balanced, Serenade and Bass presets, each of which you can fine-tune: Cadence starts your custom EQ from the preset's shape, and a switch flips between the original and your version so you can tune by ear.
- A six-band custom EQ you shape by dragging points on a curve. Saved on the earbuds, with your own named sounds to switch between. The editor stays locked until you tap **Edit**, so scrolling past it can never change your sound.
- BassWave, with how deep it goes.
- Game mode, high-quality audio (LHDC), in-ear detection and dual connection.

**Controls**
- Choose what each gesture does on each earbud: tap, double-tap, triple-tap, slide and touch and hold, plus answer, end and decline during calls.
- **Switch noise mode** cycles through all four modes, or only the ones you pick.
- **Switch track** on slide skips between tracks; **Volume control** changes the volume.

**And**
- Now playing with artwork, play, pause and skip (with Notification access).
- Ring each earbud on its own to find it, at one steady volume; Cadence warns you first if one is in your ear. A sound check plays a chime in each ear.
- Alert volume for the earbuds' own sounds.
- A liquid glass design: switches, sliders and the tab bar lift, clear and magnify under your finger. Light, dark or Auto theme, with Pearl and five more colours, or any colour you like.
- Smooth and light: nothing is drawn while you're not touching it, and nothing runs in the background unless you turn on Live battery.
- Quiet notices in the app's own colours, which you can tap away.

## Privacy

Cadence has **no internet permission**: nothing leaves your phone. Bluetooth is used only to talk to your earbuds, and Bluetooth scanning is declared as never used for location. Notification access is optional and used only to show the song that's playing.

## Download

Get the latest APK from [Releases](../../releases/latest), about 1.5 MB. Requires Android 8.0 or newer.

> The earbuds allow one app to control them at a time. Cadence lets go of the connection whenever it leaves the screen, so it and HeyMelody don't block each other. The exception is Live battery, which is off by default: while it's on and the earbuds are connected, Cadence keeps the connection, so other earbud apps can't connect.

## Building

Open the project in Android Studio, or run:

```sh
./gradlew assembleDebug          # debug build
./gradlew testDebugUnitTest      # unit tests
```

A local `assembleRelease` is signed with the debug key so it installs for testing. Published releases are built and signed by CI.

## Releases

Releases are built by GitHub Actions when a version tag is pushed:

1. Set `versionName` (and bump `versionCode`) in [`app/build.gradle.kts`](app/build.gradle.kts).
2. Write the release notes in `.github/release-notes/v<version>.md`.
3. Commit and push to `main`, then tag and push the tag: `git tag v1.1.0 && git push origin v1.1.0`.

The [release workflow](.github/workflows/release.yml) checks that the tag matches `versionName`, runs the unit tests and lint, builds a signed APK, checks that it isn't debug-signed, and publishes a GitHub release with `cadence-v<version>.apk` and its SHA-256. Every push to `main` and every pull request runs the [CI workflow](.github/workflows/ci.yml): tests, lint and a debug build.

Signing uses four repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`.

### Store assets

[`docs/images/store`](docs/images/store) has the captioned screenshots (1080×1920) and the feature graphic (1024×500). The plain screenshots they're made from are in [`screens/`](docs/images/store/screens), taken from a debug build's demo mode (`adb shell am start -n com.shayor.cadence/.MainActivity --ez demo true`). [`tools/store_images.sh`](tools/store_images.sh) rebuilds them all with any Chromium-based browser; the layout is in [`tools/store_images.html`](tools/store_images.html).

## Credits

- The Buds 4 control protocol follows the MIT-licensed reverse-engineering notes in [OP-Buds-4-PC-Controls](https://github.com/Megalodon-sharky/OP-Buds-4-PC-Controls); Cadence is an independent Kotlin implementation.
- [Manrope](https://github.com/sharanda/manrope) typeface (a subset: Latin, weights 400 to 700), under the SIL Open Font License ([`licenses/Manrope-OFL.txt`](licenses/Manrope-OFL.txt)).

Cadence is an independent project, not affiliated with or endorsed by OnePlus or OPPO. OnePlus and OnePlus Buds are trademarks of their owners.
