# Privacy

Watt does not have internet or location permissions, require an account, collect analytics, or store charging history. It reads battery status, voltage, charge current, power connection and screen state through Android's local APIs. Measurements are shown locally in the app, widgets, optional notifications and wallpaper/screen saver.

The monitor is opt-in. If enabled, a foreground service and boot receiver let it resume operation without polling periodically while unplugged. The user's display placement and settings are stored in the application's private preferences. An optional photo is selected with Android's system picker and a resized copy is stored in private app storage; choosing Use black removes that copy. Neither the photo nor battery information is sent over the network. The app does not request broad storage, accessibility, device identification or overlay permissions.
