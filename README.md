# StillTune

A minimal, native, offline Android guitar tuner. No accounts, advertising, network permission, or external runtime dependencies.

## Features

- **Auto:** recognizes the nearest standard guitar string from live microphone input.
- **Manual:** tap any of the six string buttons to lock the target; tap Auto to return to automatic detection.
- Live frequency, target frequency, cents deviation, flat/sharp meter and tuning guidance.
- Green in-tune indicator within ±3 cents, based on A4 = 440 Hz.
- Standard six-string tuning: E2 (82.41 Hz), A2 (110 Hz), D3 (146.83 Hz), G3 (196 Hz), B3 (246.94 Hz), E4 (329.63 Hz).
- YIN-style fundamental pitch estimation, smoothing and rejection of silence/unpitched noise.
- Dark native interface, remembered mode and selected string, screen stays awake while tuning.
- Microphone is used only while the activity is in the foreground. Audio is processed in memory, not saved or transmitted.

## Build an APK on GitHub (no local Android SDK needed)

1. Extract this archive. Create an empty GitHub repository and upload/push the **contents** of the StillTune folder, including `.github/workflows/android.yml` (hidden folders may need to be enabled in your file manager).
2. Open the repository's **Actions** tab. Select **Build Android APK** and run the workflow if it has not started automatically.
3. When the job succeeds, open its run summary and download the **StillTune-APK** artifact. Extract the artifact ZIP to get `app-debug.apk`.
4. Transfer the APK to your phone and install it. Android may ask you to allow installation from the app opening the APK.

This is a debug-signed APK intended for personal testing, not a production Play Store release.

## Build locally

Requires JDK 17, Gradle 8.9, Android SDK platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` or create `local.properties` with `sdk.dir` pointing to your SDK. Open the root directory in Android Studio (use Gradle 8.9), or run:

```sh
gradle :app:assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`. A Gradle wrapper is not bundled; the GitHub workflow installs the pinned Gradle version directly.

## Tests and limitations

Run `bash tests/run.sh` using a JDK. The dependency-free test harness verifies 78 assertions over synthetic guitar-like harmonic signals at 44.1 and 48 kHz, detuned notes, auto-target selection, silence, noise and cents math.

These tests have passed in the source generation environment. The Android SDK and Gradle were unavailable there, so the APK build, visual rendering, device microphone permissions, latency and physical guitar accuracy have **not** been verified on a phone. The included CI workflow is configured to build the APK but has not been executed in that environment.

Supported Android versions: Android 7.0 (API 24) and above. This is a monophonic tuner: pluck one string at a time. Auto mode chooses the nearest standard target; for a heavily detuned or newly installed string, select its target manually and tune cautiously. No alternate tunings or reference-tone playback in this version. “Auto” means automatic string detection, not physical tuning or pitch correction.
