<div align="center">

# Better Night Light (fab fork)

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" width="192" alt="Better Night Light icon"/>

A fork of [paulsnuff/BetterNightLight](https://github.com/paulsnuff/BetterNightLight) that lets Night Light go **below the system's minimum color temperature**, down to 700 K.

</div>

## Install this fork

- [BetterNightLightPlus.apk](https://github.com/fabiantorrestech/android-apps/releases/download/betternightlightplus/BetterNightLightPlus.apk): always the newest release build, from the [app hub](https://fabiantorrestech.github.io/android-apps/), listed as "Better Night Light+".
- [BetterNightLightPlus-debug.apk](https://github.com/fabiantorrestech/android-apps/releases/download/betternightlightplus/BetterNightLightPlus-debug.apk) installs as a separate `.debug` app. Don't run its schedule at the same time as the release app, because both control the same Night Light.
- The fork uses the original's app ID but a different signing key. Uninstall the original app before installing the fork.
- To keep your settings, use **Settings → Backup → Export settings** first; after installing the fork, use **Import settings**. (The original app has no export, so this only works between fork builds.)

## What this fork changes

Some ROMs clamp Night Light to a minimum color temperature (2500 K on the Nothing Phone (3)). Upstream writes the temperature as a system setting, which the system clamps, so anything below that minimum looks the same as the native slider at its maximum. This fork adds a second way to write the temperature that the system does not clamp.

| | Original | This fork |
|---|---|---|
| Color temperature range | 1000 K – 6500 K | **700 K – 6500 K** |
| How the temperature is written | `Settings.Secure` value only, clamped by the system | Choice of **Standard** (original) or **Deep** (not clamped) |
| Below the system minimum (e.g. 2500 K) | No visible change | **Applied with Deep** |
| When Shizuku isn't running | — | Deep falls back to Standard, shows a warning in Settings, and retries every minute |
| Backup | — | **Export / import all settings** as a `.json` file (Settings → Backup) |

### Temperature method (Settings → Temperature method)

- **Standard:** the original behavior. It writes `night_display_color_temperature`, which the system clamps to its configured range.
- **Deep:** calls the system's Night Light service directly (`IColorDisplayManager.setNightDisplayColorTemperature`) through Shizuku. The call runs as the shell user, which holds `CONTROL_DISPLAY_COLOR_TRANSFORMS`, and is not clamped.
  - Requires **Shizuku** (or a compatible alternative such as Shizuku+) to be running. Granting the permission once over ADB or root is enough for Standard, but not for Deep.
  - The helper process stays bound while the app runs, rather than starting a new one every minute.

### Settings backup (Settings → Backup)

- **Export settings** saves everything the app stores (schedule, phases, strengths, location choice and coordinates, temperature method, theme, language) to a `.json` file through Android's file picker.
- **Import settings** replaces your settings with the ones in the file. Settings the file doesn't contain are left unchanged. The file is fully checked before anything is applied, so a broken file changes nothing.
- The file includes your approximate location if you use sunrise and sunset, so be careful where you share it.

### Limits to know

- **Night Light can't make the screen red.** Android's Night Light keeps red at full and lowers only green and blue. Even at 0 K, its formula leaves green at about 39%, so very low temperatures look amber or orange rather than red.
- **700 K is the floor.** At about 670 K the formula's blue value reaches zero and then goes negative, which gives unpredictable results.
- **Other color changes can reset it briefly.** Turning on color correction (or similar settings) makes the system re-apply its clamped value. The app restores the Deep value on its next minute-long tick.
- **Same app ID as the original, different signing key.** Uninstall the original app before installing this fork. Its settings can't be exported, so set them up again once.

### Tested on

- Nothing Phone (3), Nothing OS 5.0 (Android 17), with Shizuku+.

### Building

```sh
./gradlew assembleDebug     # debug build (app ID + ".debug")
./gradlew assembleRelease   # release build
```

- The fork's published builds are signed with the owner's key. Gradle reads it from the `PERSONAL_KEYSTORE_FILE`, `PERSONAL_KEYSTORE_PASSWORD` and `PERSONAL_KEYSTORE_ALIAS` properties.
- Without those properties, the build falls back to the original's signing options (`SIGNING_*` environment variables, then `app/dev-release.keystore`).

---

# Original README (upstream)

> Features this fork changes are ~~struck through~~, with the fork's behavior noted below them.

## ~~Installation~~

> **Fork:** these links install the **original** app, not this fork. See [Install this fork](#install-this-fork).

<div align="center">

[<img src="docs/images/badge_obtainium.png" width="323" alt="Get it on Obtainium"/>](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.paulsnuff.betternightlight%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fpaulsnuff%2FBetterNightLight%22%2C%22author%22%3A%22paulsnuff%22%2C%22name%22%3A%22Better%20Night%20Light%22%7D)[<img src="docs/images/get-it-on-github.png" width="323" alt="Get it on GitHub"/>](https://github.com/paulsnuff/BetterNightLight/releases/download/v1.0.3/BetterNightLight-1.0.3.apk)

</div>

## Requirements

- **Android 10 (API 29) or higher**
- One of the following options to grant the app the permissions required to control Night Light:
  - **ADB**
  - **Shizuku** (or compatible alternatives)
  - **Root** access

> **Fork:** the Deep temperature method also needs Shizuku running.

> [!WARNING]
> This app has only been tested on emulators and a Pixel 10 Pro. Use it at your own risk.

## Screenshots

<p align="center">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="24%" alt="Screenshot 1"/><!--
--><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="24%" alt="Screenshot 2"/><!--
--><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="24%" alt="Screenshot 3"/><!--
--><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="24%" alt="Screenshot 4"/>
</p>

## Features

- **Flexible scheduling** - manual start/end times or automatic sunrise & sunset based on your location (auto-detected or entered manually).
- **Night phases** - go beyond a simple on/off schedule:
  - **Base** phase covering the main part of the night,
  - **Boost** phase with a stronger filter later at night,
  - **Force off** phase after which the filter stays off.
- ~~**Adjustable strength** - set the color temperature anywhere from 1000 K to 6500 K, for each phase separately.~~
  - **Fork:** 700 K to 6500 K for each phase separately. Below the system's minimum, only the Deep method has a visible effect.
- **Smooth transitions** - apply changes instantly or ramp gradually across the night.
- **Reliable automation** - a foreground service keeps the schedule up to date, backed by periodic work as a safety net. Everything restarts automatically after a reboot.

## Why?

Not all ROMs expose advanced Night Light scheduling, and the built-in options are often limited to a simple sunset-to-sunrise toggle. Better Night Light fills that gap by controlling the system's native Night Light directly.

Why use the native Night Light instead of overlay apps?

- **True color transformation.** Native Night Light adjusts each pixel's R, G, and B values directly in the GPU rendering pipeline, *before* the image is displayed. Overlay apps simply draw a semi-transparent layer on top of the already-rendered image, which washes out contrast and mutes saturation.
- **Zero performance cost.** The system-level approach adds no extra GPU or battery load, whereas an overlay layer must be rendered every single frame.
- **Complete coverage.** Night Light applies its transform at the final display pipeline stage, so it uniformly covers every visible pixel - including privileged system UI like the notification shade and lock screen, above which overlay apps cannot render.

## License

Licensed under the [GNU GPL v3](LICENSE) or any later version.
