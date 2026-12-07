# Drowse

**Drift off. We’ll turn it off.**

Drowse is an offline Android sleep timer. Start a countdown and continue using your phone. Drowse locks the screen when the timer ends. You can pause, resume, extend, or cancel the countdown from the app or its ongoing notification, and enable a draggable floating timer for use over other apps.

## Build and run

The app supports Android 8.0 and later. On Linux, install JDK 17, GNU Make, Bash, `curl`, and `unzip`. From the repository root, run:

```sh
make setup
make check
```

Setup installs the pinned SDK packages and verifies the Gradle Wrapper. The SDK defaults to `~/Android/Sdk`. You can set another path with `ANDROID_HOME` in a local `.env` file.

With USB debugging enabled and your phone visible in `adb devices`, install the debug build:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n local.drowse/.MainActivity
```

Drowse asks for device administrator access the first time you start a timer. Overlay and notification access are optional and can be managed in Settings. Closing the main screen normally leaves the timer running. A force-stop or process termination can end the timer, and Android can defer execution while the phone is asleep. Some apps block overlays. Locking the screen may leave background audio playing.

## Development commands

| Command | Purpose |
| --- | --- |
| `make build` | Assemble the Drowse debug APK |
| `make test` | Run Drowse lint and countdown unit tests |
| `make check` | Build and check Drowse and the Android toolchain fixture |
| `make clean` | Remove build outputs for both projects |
| `make smoke` | Build and check the standalone `tools/android-smoke` fixture |
| `make benchmark` | Measure the fixture using Python 3 and a Linux user systemd session |

GitHub Actions runs the same setup and checks. See [CONTRIBUTING.md](CONTRIBUTING.md) for development and review expectations.
