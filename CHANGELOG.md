# Changelog

## 1.5 (2026-12-31)

### Fixed
- **Overlay corner offset** now moves the time and battery boxes sideways only, inwards from the screen edges.
- **Player menus:** opening subtitles, audio, settings, chapters, decoder, custom aspect or the queue hides the controls behind it; they come back when the menu closes. While adjusting the corner offset in the player menu you can now see the boxes move.

## 1.4 (2026-12-31)

### New
- **Subtitles stay visible:** when the player controls are showing, subtitles move up above the progress bar and slide back down when the controls hide.
- **Overlay corner offset:** one slider moves the time and battery boxes away from their corners by the same amount (player menu → Overlays, or Settings → Player Interface).
- **Low battery mode:** at 20% battery or below (not charging), or when Battery Saver is on, the tab bar and player switch to the Solid style to save power. Turn it off in Settings → Liquid Glass → Battery.

## 1.3 (2026-12-26)

### New
- **In-app updates:** a popup with the changelog when a new version is released. Turn it off or check manually in **Settings → Updates**.
- **One permission for everything:** allow "All files access" once and moving, copying, renaming and deleting never ask for confirmation again.

### Fixed
- **Renaming or moving** a video, or renaming its folder, keeps its resume position, watch history and chosen subtitle.
- The **Glass** subtitle style preview now shows the glass look.

### Changed
- PrismPlay now has internet permission, used only to check GitHub for new versions.
- APKs are now built automatically on GitHub for each release.

## 1.2 (2026-12-26)

### Improved
- **Liquid glass progress bar:** the seek bar is white inside a dark glass capsule, matching the other glass controls (Standard, Thick and Slim styles).
- **Liquid glass subtitles:** the "Glass" subtitle background is now real liquid glass, darkened so text stays readable.
- **Time and battery overlay:** sits at the top edge in small, dark liquid glass boxes, with a green charging icon.

## 1.1 (2026-12-25)

### Fixed
- **Move and copy** now work into any folder. PrismPlay asks once for "All files access".
- **Renaming** no longer asks for confirmation every time (with All files access). The file extension is kept.
- **Rename box** is now clearly visible in dark mode, with the keyboard opening right away.
- **Tap to seek** no longer works while the controls are locked.
- **Player reopens on the right video** after Android closes the app in the background, paused where you left it.

### Improved
- **Volume buttons** show PrismPlay's own volume bar while a video plays, including boost above 100%.
- **Volume boost:** only the part above 100% is shown in red.
- **Player settings menu:** brighter option cards; the Info tab now matches the other tabs.
- **Time and battery overlay** sits at the top edge with a liquid glass background.

## 1.0 (2026-12-25)

First release of PrismPlay.

### Highlights
- **MPV engine** with hardware and software decoding, subtitles, audio tracks and chapters
- **Real liquid glass** on the tab bar, player controls and buttons, with progressive blur
- **iOS-style settings** with liquid glass switches and SF Pro Display font
- **Player menus** with a frosted glass background over the video
- **Gestures:** seek, volume, brightness, double tap and press and hold for 2x speed
- **Library:** Folders and Videos tabs, list or grid, separate sort and layout for each
- **Personalisation:** custom accent colour, 8 app icon colours, fonts and start-up tab
- Picture-in-Picture, background playback, screenshots and resume playback
- **Private:** no internet permission, no ads, no tracking
