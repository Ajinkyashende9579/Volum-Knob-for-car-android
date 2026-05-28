# Floating Volume

Floating Volume is an Android overlay app that gives you a modern floating volume knob for media control. It is designed for quick access over other apps, with gesture controls for volume, playback, track changes, and media seeking.

## Features

* Floating media volume knob shown over other apps
* Modern circular knob UI with light, dark, and custom theme support
* Center tap on the knob for play/pause
* Three-finger gestures for volume, playback, track switching, and seeking
* Four-finger tap to close the expanded knob and restore normal touch
* Optional bottom-right docked knob mode, partially outside the screen edge
* Optional movable knob mode with saved position
* Fixed-position options including left, center, right, top, and bottom placements
* Knob size and opacity settings
* Floating icon size and opacity settings
* Start service from the app or Quick Settings tile
* Start on boot option
* YouTube Music/media-session seek support through Notification Access
* Individual settings toggles for every added gesture

## Gesture Controls

Gestures work while the expanded knob overlay is open.

### Tap Gestures

* Tap center of knob: play/pause media
* Three-finger tap anywhere on the overlay: play/pause media
* Four-finger tap anywhere on the overlay: close the knob and return normal touch control

### Quick Three-Finger Swipes

Quick swipes trigger one action:

* Swipe up: volume up one step
* Swipe down: volume down one step
* Swipe right: next track
* Swipe left: previous track

### Hold-and-Drag Gestures

Hold three fingers for about 0.5 seconds, then move:

* Hold, then drag up: smoothly increase media volume
* Hold, then drag down: smoothly decrease media volume
* Hold, then drag right: seek forward in the current track
* Hold, then drag left: seek backward in the current track

For YouTube Music and some other players, enable Notification Access from the app setting **Enable YouTube Music seek support**. This lets Floating Volume use Android MediaSession seeking when media key seeking is ignored by the player.

## Settings

### Appearance

* Light theme
* Dark theme
* Custom theme

### Floating Interface

* Floating icon opacity
* Knob opacity
* Floating icon size
* Knob size
* Dock knob to bottom-right corner

### Volume Interface

* Start on boot
* Save last position
* Enable movable volume dialog
* Fixed dialog position

### Gesture Settings

Each gesture can be enabled or disabled separately:

* Three-finger tap play/pause
* Three-finger swipe up
* Three-finger swipe down
* Three-finger swipe right
* Three-finger swipe left
* Four-finger tap close knob
* YouTube Music seek support

## Permissions

Floating Volume uses these Android capabilities:

* Display over other apps: required for the floating icon and knob overlay
* Foreground service: keeps the floating control service active
* Receive boot completed: supports start on boot
* Notification Access: optional, used only for active media-session seeking support

## Build and Install

Build the debug APK:

```bash
GRADLE_USER_HOME=/tmp/floatingvolume-gradle ./gradlew --no-daemon assembleDebug
```

Install on a connected Android phone:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Launch:

```bash
adb shell monkey -p com.android.mycax.floatingvolume 1
```

## Notes

Android overlay apps cannot detect a full-screen gesture after the overlay is closed. Because of this, the four-finger gesture closes the knob and restores normal phone touch, but reopening must be done from the floating icon or Quick Settings tile.

Media seeking depends on the active player. Floating Volume tries MediaSession seeking first when Notification Access is enabled, then falls back to Android media key events.

## License

Copyright 2018 Adam Myczkowski

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
