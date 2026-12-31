# Watt — Android charging power meter

See estimated real-time battery charging wattage on Android, rather than just “charging rapidly.” Watt runs entirely on-device, with no account, ads or network access.

**[↓ Download v1.0](https://github.com/nas007-lab/watt/releases/download/v1.0/Watt-1.0.apk)** · [Release notes](https://github.com/nas007-lab/watt/releases/tag/v1.0) · [SHA-256 checksums](https://github.com/nas007-lab/watt/releases/download/v1.0/SHA256SUMS.txt)

Android 12+ · signed APK

[![Watt charging power meter with simulated dashboard and lock-screen display](screenshots/share-card.png)](https://github.com/nas007-lab/watt/releases/tag/v1.0)

Watt is a small, entirely on-device utility that estimates live charging power entering your battery. It reads the battery voltage and net charge current from Android's BatteryManager, converts them to watts and presents the reading on a dashboard, notification, widget, lock-screen wallpaper and charging screen saver. No network connection or sign-in is required.

## Quick start

1. Install the APK.
2. Enable the charging monitor and optionally allow notifications.
3. Plug in and choose a notification, widget, wallpaper display or charging screen saver.

## Screenshots

Simulator-rendered app screens using example battery measurements (18.4 W and 71% charge). These are not measurements from a user's device.

<p>
  <img src="screenshots/power.png" width="260" alt="Watt charging power dashboard displaying simulated battery readings" />
  <img src="screenshots/placement.png" width="260" alt="Adjustable wattage badge on an example lock screen" />
</p>

**Home-screen widget**

<img src="screenshots/widget.png" width="260" alt="Charging power widget with simulated 18.4 watt reading" />

## Download and setup

Download the signed APK from [Releases](../../releases) (Android 12 or later). This public edition installs as a separate application with an empty set of preferences.

1. Open Watt, turn on **Charging monitor**, and allow notifications. Enable lock-screen notifications if desired.
2. Plug in. The first reading may take a few seconds. Unplugging removes the charging notification; a quiet standby notification keeps the listener available for the next connection.
3. Choose how you want the reading displayed.

## Display options

- **Always-on display:** On devices that support it, enable your system's ambient or always-on display. The numeric notification icon shows rounded watts. Android and the manufacturer decide whether that icon is displayed. Wake the lock screen for the decimal value.
- **Lock screen placement:** Select a photo or leave the background black; adjust the alignment and height. Preview and apply the optional live wallpaper through Android. Some devices apply it to both home and lock screens. This replaces the selected wallpaper; select another wallpaper to remove the badge. Watt does not change the native system charging label.
- **Charging screen saver:** Choose Watt in Android's screen saver settings, set it to run while charging, and allow the display to time out. Tap to leave. The meter and clock shift once per minute to reduce static display wear. A screen saver can use more power than an ambient display.
- **Widget:** Add Watt from your launcher's widgets list. Standard lock-screen widget support depends on the launcher and Android version. Enable the monitor for live updates.

The wallpaper and screen saver work without notification permission. To disable automatic notifications, turn off Charging monitor. Force-stopping Watt also stops the monitor until the app is opened again.

## What is measured?

Android supplies battery voltage in millivolts and net current in microamps. Watt calculates watts as voltage × current ÷ 1,000,000,000. For example, 4,000 mV × 4,500,000 µA = 18.0 W.

This is an estimate of **net power entering the battery**, not power drawn from the charger or wall. An external USB meter can report a higher reading. The app does not infer a rate from advertised charger wattage or system charging text. Sensor availability, current polarity and accuracy depend on the hardware.

The sampler checks roughly every two seconds while awake and every twelve seconds asleep, subject to Android scheduling, and does not poll periodically while unplugged. A wake or power event requests a fresh measurement. Full, paused, unsupported and draining battery states have distinct displays. An available average is labeled Avg. if the instantaneous reading is unsupported. Watt has no wake lock.

## Privacy

No account, internet access, location collection, analytics, ads or charging history. Optional wallpaper images are selected through Android's file picker, resized and stored only in private app storage; Use black deletes the stored copy. No image or battery data leaves the device. See [Privacy](PRIVACY.md).

## Build and tests

The Gradle project uses Android Gradle plugin 8.7.3, SDK 35, Java 11 source, JDK 17+ and Gradle 8.9. No runtime third-party dependencies. The SDK and Gradle wrapper are not bundled.

```sh
gradle :app:assembleDebug :app:testDebugUnitTest
```

The supplied signed APK can also be built on Linux using `build-release.sh`, Android build tools 35, platform 35 and Eclipse ECJ 3.40.0. Set the environment variables documented in the script. It generates a local signing key when necessary. Your local key cannot update an app signed using a different identity. Keep signing keys private.

JUnit and Robolectric tests cover power calculations, monitor, charging states, notifications, widget, wallpaper placement and screen saver rendering. The source project originally passed 21 simulated tests; the public edition re-runs the five battery-reading unit tests and APK build/signature checks. Physical battery sensors, ambient display behavior and placement on individual devices have not been independently verified.

## References

- [Android BatteryManager](https://developer.android.com/reference/android/os/BatteryManager)
- [Android notifications](https://developer.android.com/develop/ui/compose/notifications/create-notification)
- [Android live wallpaper engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine)
- [Android screen savers](https://developer.android.com/reference/android/service/dreams/DreamService)

The original application source is made available for inspection. JUnit and Robolectric are test-only dependencies under their own respective licenses; neither is bundled in the APK.

## AI-assisted development

Developed under human direction with AI assistance from OpenAI ChatGPT and Codex. Project design, decisions and release approval remain human-led.

## Frequently asked questions

**Does Watt measure my charger’s actual output?** It estimates net battery input power from Android battery current and voltage; wall and USB charger readings may be different.

**Does it need root or an internet connection?** No.

**Can I see watts on every device’s always-on display?** The operating system and device manufacturer decide which notification icons and wallpaper modes are shown.

## Feedback and related apps

If the app is useful, consider starring it on GitHub so other people can find it. [Report a reproducible bug or suggest an improvement](https://github.com/nas007-lab/watt/issues/new/choose). Please omit private links, account names, serial numbers and personal files from reports.

Other projects: [Chess Game Review](https://github.com/nas007-lab/chess-game-review) · [Android to Windows Backup](https://github.com/nas007-lab/android-to-windows-backup).
