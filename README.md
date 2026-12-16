# Rigatoni SystemUI Tweaks

An Xposed module for rooted Android 12 that makes SystemUI look like Android 16 and adds a pile of customization on top.

<p>
  <img src="docs/status-bar.png" width="270" alt="Status bar settings">
  <img src="docs/shade.png" width="270" alt="Shade settings">
</p>

## What it does

- **Status bar:** Android 16 battery, icons and font, plug-in aura, charging colors, date next to the clock, hide the clock or notification icons, double tap to sleep, sizes and spacing (hidden on Android 15 and newer)
- **Quick Settings and notifications:** Google Sans Flex, tile color and shape, columns, see-through shade, custom carrier name, notification corner radius, hide the footer buttons (columns, notification radius and heads-up time hidden on Android 15 and newer)
- **Lock screen:** clock color, font and size, custom message, hide the lock icon, shortcuts, date or status bar
- **Settings app:** Google Sans Flex, custom homepage title, hide search and suggestions
- **System:** double press power for the flashlight, hide the gesture bar, animation speed
- **Updates itself** from this repo's releases

## Android 15 and newer

Android 15 does not accept dimension resources in a fabricated overlay. To prevent SystemUI crashes, the app skips the overlay on Android 15 and newer. The app hides the controls that only work through that overlay: status bar height, icon gap, left padding, battery distance, status bar clock size, Quick Settings columns, notification corner radius and heads-up time. The icon size control becomes "Battery pill size" and changes only the battery pill.

## Requirements

- Android 12 (developed on LineageOS 19.1, Galaxy S4)
- Root with LSPosed, Vector or another Xposed framework

Other ROMs may have a different SystemUI, so some hooks might not apply there.

## Install

1. Download the APK from [Releases](https://github.com/rigatoni534/SystemUI-Tweaks/releases/latest) and install it
2. Enable the module for **System UI** and **Settings** in your Xposed manager
3. Restart System UI (or reboot)
4. Open the app, change things, tap **Apply**

## Auto-update

The app checks the latest release every few hours. Allow **Install unknown apps** for it once, and updates download and install on their own. You can turn auto-update off under **More**.

## Build

You need JDK 17+ and the Android SDK (platform 37).

```sh
./gradlew assembleRelease
```

The APK ends up in `build/outputs/apk/release/`, signed with your debug key. A build signed with a different key won't install over the official one.

## Credits

[Google Sans Flex](https://fonts.google.com/specimen/Google+Sans+Flex) is by Google, under the SIL Open Font License 1.1. See `FONT-LICENSE.txt`.

The 3D Android robot in the app icon is a render by the [Android Open Source Project](https://source.android.com), modified to hold a wrench. The Android robot is reproduced and modified from work created and shared by Google and used according to terms described in the [Creative Commons 3.0 Attribution License](https://creativecommons.org/licenses/by/3.0/).
