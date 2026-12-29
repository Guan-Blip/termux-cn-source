<div align="center">

# Termux CN · TZRMUX

**An unofficial, Chinese-localized fork of Termux: fully localized UI, 12 China-based mirrors with real download speed tests, custom floating menus and themes.**

[![License](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
![Android](https://img.shields.io/badge/Android-5.0%2B-3DDC84.svg)
![ABI](https://img.shields.io/badge/ABI-arm64--v8a-orange.svg)
![Package](https://img.shields.io/badge/package-com.violet-8B5CF6.svg)

**Language: [简体中文](README.md) · English**

</div>

> **Fork notice** — This repository is a third-party fork of [termux/termux-app](https://github.com/termux/termux-app), based on upstream **0.118.0** and modified on **2026-12-29**. It is not affiliated with or endorsed by the Termux project. Please report issues about this fork in [this repository's Issues](https://github.com/Guan-Blip/termux-cn-source/issues), not upstream. Upstream copyright belongs to Fredrik Fornwall and Termux contributors. The fork is released under **GPLv3 only** (see [`LICENSE`](LICENSE) and [`LICENSE.md`](LICENSE.md)).

Termux CN (TZRMUX) keeps the full terminal and package-management capabilities of upstream Termux and redesigns the UI, mirror selection and first-run experience for Chinese users. This English file describes only this fork; for upstream documentation, see the [upstream README](https://github.com/termux/termux-app/blob/master/README.md).

## Screenshots

<p align="center">
  <img src="docs/screenshots/01-home-terminal.jpg" width="19%" alt="Home terminal">
  <img src="docs/screenshots/02-settings-panel.jpg" width="19%" alt="Settings panel">
  <img src="docs/screenshots/03-recommended-packages.jpg" width="19%" alt="Recommended packages">
  <img src="docs/screenshots/04-mirror-speedtest-running.jpg" width="19%" alt="Mirror speed test running">
  <img src="docs/screenshots/05-mirror-speedtest-done.jpg" width="19%" alt="Mirror speed test results">
</p>
<p align="center"><sub>Home · Settings · Recommended packages · Speed test running · Results</sub></p>

## Differences from upstream

- **Chinese-first UI**: localized interface and messages while keeping technical terms (pkg, apt, session, etc.) in English.
- **12 China-based mirrors**: TUNA (Tsinghua), USTC, BFSU, SJTU, NJU, PKU, ZJU, Tencent Cloud, HUST, SUSTech, HIT and SDU. Opening the mirror panel runs concurrent real download speed tests (shown in MB/s or KB/s), with one-tap "auto pick fastest" and tap-to-switch. A rate guard allows at most 20 real test requests per 3-minute window; further requests silently reuse the last result for that mirror (no UI notice is shown).
- **Automatic first-run setup and repair**: first install and reinstall configure a China mirror, clean old settings, and repair common issues such as missing ffmpeg / libglslang symbols and stuck dpkg states.
- **Custom interface**: edge-docked floating card menu that does not cover the terminal, a draggable floating ball that remembers its position, a multi-session sidebar, and quick jumps to `~` and `/storage/emulated/0`.
- **Themes and backgrounds**: 8 solid and 8 gradient color schemes; the background follows the chosen scheme by default. A secondary "scene background" entry offers 10 hand-drawn realistic scenes (sunset, snowy ridge at dawn, rainy night, etc.) with matching foreground and 16-color ANSI palettes.
- **Three display styles**: Chinese edition (default), optimized edition, and stock Termux; the prompt style is configurable.
- **Startup welcome and command timing**: welcome page with greeting, date/time, current mirror, working directory and quick command reference (can be toggled off); command duration for every command or only slow ones (≥ 1 s).
- **Recommended packages**: 138 common packages in 6 groups with search and one-tap install; package lists can be imported manually or from TXT / JSON files, and exported as TXT / JSON.
- **Coexists with official Termux**: package name `com.violet` with a self-signed key and launcher name "Termux 中文版" / "Termux CN". It installs alongside official Termux (`com.termux`) without conflict. Data directories are independent, so packages, sessions and settings from the official app are not migrated; official plugins such as Termux:API and Termux:Float bind to `com.termux` and do not work with this build.

## Install

- **Prebuilt APK**: if available, APKs are attached to [Releases](https://github.com/Guan-Blip/termux-cn-source/releases). The project is currently source-build-first.
- **From source**: see the [Chinese README](README.md#从源码构建) for the complete build guide, including the required bootstrap step.

> The app uses application ID `com.violet` and a non-official self-signed certificate (`app/keystore_violet.jks`). Installing over a differently signed build with the same package name fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; uninstall the old app first and back up your data (see [Backing up Termux](https://wiki.termux.com/wiki/Backing_up_Termux)).

## Build summary

Requirements: JDK 17, Android SDK (compileSdk 36, build-tools 36.0.0), NDK 29, and `ANDROID_HOME` set. Only `arm64-v8a` is packaged.

1. Place the four upstream Termux 0.118 `bootstrap-*.zip` archives in `app/src/main/cpp/` (they are excluded by `.gitignore` upstream and not included here).
2. Run `bash patch-bootstrap.sh` from the repository root. It replaces the hard-coded package path `com.termux` with `com.violet` in place, so `$PREFIX` (`/data/data/com.violet/files/usr`) works under the new package name.
3. Build with:

```bash
export ANDROID_HOME=/opt/android-sdk
TERMUX_APP_VERSION_NAME="0.118.0-cn" TERMUX_APK_VERSION_TAG="cn" \
  ./gradlew assembleDebug --no-daemon
```

Release builds use `TERMUX_SPLIT_APKS_FOR_RELEASE_BUILDS=1` and `./gradlew assembleRelease --no-daemon` with your own signing key placed at `app/keystore_violet.jks` (the maintainer's key is not public; see the Chinese README). See the [Chinese README](README.md#从源码构建) for details and the full FAQ.

## Development and credits

- Requirements and design: 一株紫罗兰
- Code implementation: AI coding assistant (AI-assisted development)
- Testing and acceptance: 一株紫罗兰
- Upstream Termux source is copyright Fredrik Fornwall and contributors; this fork preserves attribution and license under GPLv3 and discloses its modifications and development process.

## License

Upstream `termux/termux-app` is licensed under **GPLv3 only**. Portions of `terminal-view` and `terminal-emulator` derived from Android-Terminal-Emulator are under Apache 2.0 (see [`terminal-view/LICENSE.md`](terminal-view/LICENSE.md), [`terminal-emulator/LICENSE.md`](terminal-emulator/LICENSE.md)); `termux-shared` is under MIT with an exception notice (see [`termux-shared/LICENSE.md`](termux-shared/LICENSE.md)). Full license texts ship with the source (`app/src/main/assets/CN_*.txt`) and are viewable in-app under Settings → About. The full GPLv3 text is in [`LICENSE`](LICENSE); redistribution must keep the original attribution and GPLv3 notices, mark modifications with a relevant date, and release corresponding source under GPLv3. See [`LICENSE.md`](LICENSE.md) for details.
