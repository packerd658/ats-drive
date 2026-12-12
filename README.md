# ATS Drive

An Android Auto app that puts American Truck Simulator on your car screen, using [TruckNav](https://trucknav.app) running on the gaming PC.

- **Map:** TruckNav's map fills the Android Auto map surface (via the `/maps/navvoice.html` page for spoken directions). Zoom, pan and taps are passed through.
- **Overlay:** speed (red when over the limit), a US speed-limit sign, gear, fuel, range and cruise speed.
- **Route card:** job destination, distance left and ETA from the game's GPS.
- **Truck and Job screens:** fuel, wear, cruise, rest stop, odometer; cargo, route, deadline and pay.

Data comes from TruckNav's telemetry WebSocket (`ws://<PC>:30001`); the map from `http://<PC>:8628`.

## Setup
1. Build with `gradlew assembleDebug` (JDK 17+) and install the APK on your phone.
2. Open ATS Drive on the phone, enter the PC's address and tap **Save and test connection**.
3. To see it in Android Auto, it has to be installed from Google Play; see [Getting it into Android Auto](#getting-it-into-android-auto).
4. Allow ports 8628 and 30001 through Windows Firewall on the PC.

Written for a head unit built from [ats-headunit](https://github.com/packerd658/ats-headunit), wired or through a Carsifi wireless adapter, but works with any Android Auto screen. Wired is easiest: the phone stays on your home Wi-Fi, so it reaches the PC directly. With a wireless adapter the phone's Wi-Fi may join the adapter instead; then put the PC's Tailscale address in the fallback setting.

## Screenshots

> These are **mockups** of the car screens, drawn to match what the app shows. Real screenshots will replace them once the head unit is running.

![Map screen: TruckNav map with route card, speed, speed limit and fuel](docs/ats-map.png)

| Truck | Job |
|---|---|
| ![Truck screen](docs/ats-truck.png) | ![Job screen](docs/ats-job.png) |

## Getting it into Android Auto

Android Auto only lists apps of this kind when they come from Google Play; its **Unknown sources** setting [doesn't apply to them](https://developer.android.com/training/cars/testing). An APK installed by hand opens on the phone but never appears on the car screen. To run your own build, upload it to the **Internal testing** track of your own Play Console account (change `applicationId` first, since every app on Play needs its own) and install it from the test link. Uninstall any hand-installed copy before that; the two are signed differently.

`gradlew bundleRelease` makes the bundle to upload. It is signed if `~/.play-signing/upload.properties` exists with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.

## License

MIT, see [LICENSE](LICENSE).
