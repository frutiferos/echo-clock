# Echo Clock

A minimal black and white clock app for the Echo Show 5 running LineageOS. Clock, alarms, timers, stopwatch and widgets, with no internet permission, ads or trackers.

![Clock](docs/clock.png)

| | |
|---|---|
| ![Alarms](docs/alarms.png) | ![Ringing alarm](docs/ringing.png) |
| ![Timers](docs/timers.png) | ![Stopwatch](docs/stopwatch.png) |
| ![Advanced alarm settings](docs/alarm-advanced.png) | ![JetBrains Mono](docs/jetbrains-mono.png) |

## Features

- **Clock** that fills the screen. The menu hides after 5 seconds and comes back with a tap.
- **Alarms** set with number keys or a dial, with names, days, a custom snooze time, and an option to ring again if nobody answers. The sound fades in over 10 seconds.
- **Timers**, as many as you like at once. Tap a running timer to pause it or add time, swipe up to start another.
- **Stopwatch** with laps.
- **Ringing takes over the whole screen**, even on top of a kiosk app. Volume down dismisses, volume up snoozes.
- **Three widgets:** time and date, time only, and no background.
- 24-hour or 12-hour time, system font or JetBrains Mono.

## Install

Download `EchoClock.apk` from the [latest release](https://github.com/frutiferos/echo-clock/releases/latest), then:

```sh
adb install -r EchoClock.apk
adb shell appops set io.github.frutiferos.clock SYSTEM_ALERT_WINDOW allow
```

The second line lets alarms cover other apps. You can also allow it from the app's settings screen.

Made for the 960 x 480 screen of the Echo Show 5 (1st and 2nd generation) on LineageOS 18.1. The layout scales, and the app accepts Android 5.0 and up, but other devices are untested. This is a new app, so try an alarm on your own device before you rely on it.

## Permissions

| Permission | Why |
|---|---|
| Start after a restart | Sets your alarms again |
| Keep awake | Keeps the device on while something rings |
| Show over other apps | Lets alarms cover the screen |

## When nobody answers

- An alarm rings for 5 minutes, then stops.
- With "Ring again" on, it rings for 1.5 minutes, waits 25, and rings again. The last ring lasts 5 minutes.
- A timer rings for 5 minutes, then stops.

## Build

No Gradle or Android Studio needed. On Ubuntu 24.04:

```sh
sudo apt install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 openjdk-17-jdk-headless
./build.sh
```

The first build makes its own signing key (`key.jks` and `key.pass`). Keep both private. An APK signed with your key cannot update one signed with another.

To run the tests, which tap through the real screens on a computer and save pictures in `out/shots`:

```sh
sudo apt install fonts-roboto-unhinted libandroid-json-java
test/run.sh
```

## Code

| File | What it does |
|---|---|
| `Data.java` | Everything the app remembers, and the rules for alarms and timers |
| `Ui.java` | Drawing and touch |
| `ClockView.java` | Clock, alarms, timer, stopwatch, settings |
| `RingView.java`, `RingActivity.java` | The ringing screen and volume buttons |
| `RingService.java` | Sound, fade in, automatic stop |
| `Store.java`, `Receiver.java` | Saving, and waking up on time |
| `ClockWidget.java` | The three widgets |

## License

[MIT](LICENSE). JetBrains Mono is included under the [SIL Open Font License](assets/JetBrainsMono-LICENSE.txt).

Built with Claude. Not affiliated with Amazon.
