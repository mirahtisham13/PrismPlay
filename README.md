<div align="center">

<img src="images/play_store_icon_512.png" width="120" alt="PrismPlay icon"/>

# PrismPlay

**A fast, beautiful Android video player powered by MPV, with a real iOS-style liquid glass interface.**

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?logo=jetpackcompose&logoColor=white)
![Engine](https://img.shields.io/badge/Engine-MPV-691F69)
![License](https://img.shields.io/badge/License-MIT-blue)

</div>

---

## About

PrismPlay plays almost any video file on your phone using the MPV engine, wrapped in a clean, modern interface inspired by iOS. Player controls, buttons and the tab bar are made of **real liquid glass**: they bend, blur and tint whatever is behind them, so the interface feels alive over your videos.

No ads, no tracking and no account. Your videos, history and settings stay on your device. The only thing PrismPlay uses the internet for is checking GitHub for new versions, which you can turn off in **Settings → Updates**.

## Screenshots

<p align="center">
  <img src="images/folders.jpg" width="220" alt="Folders"/>
  <img src="images/player.jpg" width="220" alt="Player with liquid glass controls"/>
  <img src="images/settings.jpg" width="220" alt="Settings"/>
</p>
<p align="center">
  <img src="images/appearance.jpg" width="220" alt="Appearance: font, accent colour and app icon"/>
  <img src="images/liquid_glass.jpg" width="220" alt="Liquid glass customisation"/>
</p>
<p align="center">
  <img src="images/player_landscape.jpg" width="680" alt="Landscape player"/>
</p>

## Features

### 🎬 Playback
- **MPV engine**: plays MKV, MP4, AVI, WebM and nearly every other format and codec
- **Decoder choice**: Auto, hardware (MediaCodec) or software decoding, switchable while playing
- **Subtitles and audio**: pick embedded subtitle and audio tracks on the fly
- **Chapters**: jump between chapters, with skip buttons in the controls
- **Aspect ratio and zoom**: fit, crop, stretch or original size; pinch to zoom and pan
- **Picture-in-Picture** with previous, play/pause and next controls
- **Background playback**: keep listening after you leave the player
- **Screenshots**: save the current frame with one tap
- **Resume playback**: every video continues where you stopped, with a watch history
- **Auto-play next** video in the folder
- **Lock controls** so pocket touches don't interrupt playback

### 👆 Gestures
- Swipe left/right to **seek**
- Swipe up/down on the right for **volume** (blue) and on the left for **brightness** (amber)
- **Double tap** to play/pause, skip forward or rewind, with an adjustable seek duration
- **Press and hold for 2x speed**, released the moment you let go
- **Two- and three-finger taps** for screenshot or pinch-to-zoom

### 📁 Library
- Browse by **Folders** or see **all Videos** at once
- **List or grid** layouts with video thumbnails
- **Separate sort order and layout** for the Folders tab, the Videos tab and videos inside a folder
- **Search** across your library
- **Rename, copy, move and delete** videos and folders
- Built-in **storage explorer**
- **Vertical feed**: swipe through your videos one after another
- Open videos straight from your file manager or any other app

### 💧 Liquid Glass Design
- Real refraction, blur and vibrancy on the tab bar, player controls and buttons
- **Liquid tab bar**: the selection swells into a glass droplet that follows your finger
- **Progressive blur** under the top bar while you scroll
- Fine-tune everything: blur radius, refraction height and amount, tint, chromatic aberration, depth, vibrancy, edge highlight, glow and shadow, with a live preview
- Four glass styles: Liquid, Clear, Frosted or Solid

### 🎨 Personalisation
- **Custom accent colour**: presets or any colour from the built-in colour picker
- **8 app icon colours**: Blue, Purple, Teal, Green, Orange, Red, Pink and Graphite
- **Fonts**: iOS (SF Pro Display), System, Sans, Serif and Mono, plus text size
- **Start-up tab**: open the app on Folders, Videos or Settings
- **Custom control layout**: rearrange the player buttons on an interactive preview
- Seekbar style, icon size, remaining time, status bar overlay and more
- **High contrast** and **Reduce motion** options
- **Export and import** all your settings as a JSON backup
- **In-app updates**: get a popup with the changelog when a new version is released, or check manually in Settings → Updates

## Requirements

| | |
|---|---|
| **Android version** | 8.0 (Oreo) or newer |
| **Architecture** | arm64-v8a |
| **Liquid glass refraction** | Android 13+ |
| **Blur effects** | Android 12+ |

Older Android versions still get the full app, with a simpler glass look.

## Download

Get the latest APK from the [Releases](https://github.com/mirahtisham13/PrismPlay/releases) page. See [CHANGELOG.md](CHANGELOG.md) for what changed in each version.

## Building from Source

1. **Clone the repository**
   ```bash
   git clone https://github.com/mirahtisham13/PrismPlay.git
   cd PrismPlay
   ```
2. **Add the MPV library.** It is too large for the repository. Download `mpvlib.aar` from
   [mpvlibAndroid releases](https://github.com/SunnyVishnu3/mpvlibAndroid/releases/latest) and place it in `app/libs/`.
3. **Set up signing (release builds only).** Create your own keystore and a `keystore.properties` file in the project root:
   ```properties
   storeFile=your-key.jks
   storePassword=...
   keyAlias=...
   keyPassword=...
   ```
4. **Build**
   ```bash
   ./gradlew assembleRelease
   ```
   The APK will be in `app/build/outputs/apk/release/`.

**Requires:** JDK 17+ and the Android SDK (compile SDK 36).

## Built With

- [Kotlin](https://kotlinlang.org/) and [Jetpack Compose](https://developer.android.com/jetpack/compose)
- [MPV](https://mpv.io/) via [mpvlibAndroid](https://github.com/SunnyVishnu3/mpvlibAndroid)
- [Kyant Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) for liquid glass effects
- [Room](https://developer.android.com/training/data-storage/room) for watch history
- [Coil](https://coil-kt.github.io/coil/) for video thumbnails

## Bug Reports and Feature Requests

Found a bug or have an idea? [Open an issue](https://github.com/mirahtisham13/PrismPlay/issues). Please include your phone model, Android version and steps to reproduce.

## Credits

- Developed by **[Ahtisham Mir](https://github.com/mirahtisham13)**
- Liquid glass effects by [Kyant](https://github.com/Kyant0) (Apache-2.0)

## License

PrismPlay is released under the [MIT License](LICENSE).
