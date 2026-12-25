# Intro Caller (Fake Call)

Intro Caller is a lightweight Android app written in Kotlin that triggers a realistic simulated incoming call when you hold down the Volume Up button for 1.5 seconds. It works even when the screen is off or locked, gives a short vibration when armed, waits for your configured delay, and then opens a full-screen incoming call UI with your chosen caller name, number label, photo, and ringtone.

It is built for situations where you need a believable excuse to step away from a conversation or meeting without unlocking your phone or opening an app in front of anyone.

[![Download Latest APK](https://img.shields.io/github/v/release/abay-em/intro_caller?label=Download%20Latest%20APK&style=for-the-badge)](https://github.com/abay-em/intro_caller/releases/latest/download/IntroCaller-v1.5.apk)
[![All Releases](https://img.shields.io/badge/All%20Releases-GitHub-181717?style=for-the-badge&logo=github)](https://github.com/abay-em/intro_caller/releases/latest)

![Intro Caller Preview](docs/preview.png)

## Install (Android APK)

1. **[Download IntroCaller-v1.5.apk (latest)](https://github.com/abay-em/intro_caller/releases/latest/download/IntroCaller-v1.5.apk)** from [Releases](https://github.com/abay-em/intro_caller/releases/latest).
2. Open the `.apk` on your phone (Android 10+). If prompted, allow **Install unknown apps** for your browser or file manager.
3. Tap **Install**, then follow [Setup and Permissions](#setup-and-permissions) below.

## Features

- **Discreet hardware trigger**: Hold Volume Up for 1.5 seconds to arm a call. Short presses still adjust media volume normally.
- **Works locked or with screen off**: Uses a foreground service (`TriggerService`) paired with an `AccessibilityService` (`KeyService`) and a `MediaSession` `VolumeProvider` so the hold gesture registers whether the screen is on, locked, or asleep.
- **Tactile confirmation**: Vibrates once for 400 ms as soon as the 1.5 second hold is detected, so you know the timer is running without looking at the screen.
- **Configurable caller details**: Set the caller name, number/subtitle line (for example, `Mobile` or `Home +91 98765 43210`), delay in seconds (1 to 3600), custom caller picture, and custom ringtone.
- **Incoming and active call screens**: Includes a slide-to-answer / slide-to-decline pill, Wi-Fi call header, caller avatar or initial badge, live call duration timer after answering, Mute/Speaker toggle states, and an End Call button.
- **Minimal footprint**: Pure Android SDK views and Kotlin with no third-party UI dependencies.

## How It Works

Android restricts background apps from intercepting hardware keys and launching activities on their own, especially on Android 10+ and Android 14+. Intro Caller combines a few standard Android mechanisms to handle this reliably:

1. **Trigger detection (`KeyService` and `TriggerService`)**
   - When the screen is on or on the lock screen, `KeyService` (an `AccessibilityService` configured in `res/xml/keys.xml` with `flagRequestFilterKeyEvents`) catches `KEYCODE_VOLUME_UP` down/up events.
   - When the screen is off, `TriggerService` runs as a `specialUse` foreground service holding an active `MediaSession` with a silent looping `AudioTrack` and a relative `VolumeProvider`. Pressing Volume Up routes through `onAdjustVolume` even while the device is asleep.
   - Holding Volume Up for 1500 ms triggers `schedule()`, acquires a partial wake lock for the delay duration, vibrates for 400 ms, and schedules `ring()`. Releasing early cancels the hold and passes a normal volume-up adjustment to `AudioManager`.

2. **Incoming call presentation (`CallActivity`)**
   - When the delay expires, `TriggerService.ring()` posts a high-priority `CATEGORY_CALL` notification with a `fullScreenIntent` and also attempts `startActivity()` directly (supported when "Display over other apps" is granted).
   - `CallActivity` uses `showWhenLocked="true"`, `turnScreenOn="true"`, and `FLAG_KEEP_SCREEN_ON`, plays the selected ringtone (or system default), vibrates, and displays the incoming call screen.

## Requirements

- Android 10 (API 29) or higher (`minSdk = 29`, `targetSdk = 36`, `compileSdk = 36`)
- JDK 17
- Android SDK Platform 36

## Setup and Permissions

After installing the APK, open **Fake Call** and complete the setup steps shown in the app:

1. **Allow notifications**: Grant notification permission when prompted (required on Android 13+ for the foreground service and incoming call notification).
2. **Allow display over other apps**: Tap `1. Allow display over other apps` and enable the overlay permission so the call screen can appear reliably from the background.
3. **Allow full-screen notifications**: On Android 14+, tap `2. Allow full-screen notifications` so the call screen can wake and cover the lock screen.
4. **Battery optimization**: Tap `3. Battery: set to Unrestricted` so the OEM battery manager does not kill `TriggerService` while the phone is in your pocket.
5. **Turn on volume trigger (Accessibility)**: Tap `4. Turn on volume trigger (Accessibility)` and enable `Fake Call volume trigger` in Accessibility settings.
6. **Customize caller**: Enter the caller name, number line, delay in seconds, and optionally pick a caller picture and ringtone.
7. **Arm the listener**: Tap `Save and start`. You can verify everything works using `Test (same as holding volume up)` before locking the phone.

## Building from Source

### Android Studio

1. Open the project folder (`FakeCall`) in Android Studio with JDK 17 or newer.
2. Wait for Gradle sync to finish.
3. Run directly on a connected device or build an APK via **Build > Build APK(s)**.

### Command Line (Gradle)

If you have Gradle 8.13+ installed locally and `ANDROID_HOME` configured:

```bash
gradle assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk` and can be installed over USB debugging with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml                  # Permissions, CallActivity, TriggerService, KeyService
├── java/com/ab/fakecall/
│   ├── MainActivity.kt                  # Settings UI, permission shortcuts, start/test/stop controls
│   ├── TriggerService.kt                # Foreground service, MediaSession volume listener, wake lock, call scheduler
│   ├── KeyService.kt                    # AccessibilityService for lock screen / screen-on Volume Up detection
│   └── CallActivity.kt                  # Incoming call and active call UI, ringtone and vibration handling
└── res/
    ├── drawable/                        # Vector icons for call controls and status
    ├── font/google_sans.ttf             # Typography for call screen labels
    └── xml/keys.xml                     # AccessibilityService key filtering configuration
```

## Notes and Limitations

- **Reboot behavior**: `TriggerService` does not auto-start on boot. Open the app and tap `Save and start` after restarting your phone.
- **Media playback conflict**: Another app actively playing audio (music, podcasts, video) can take priority over the `MediaSession` volume buttons while the screen is off.
- **OEM background limits**: Some devices aggressively restrict background services or Accessibility services. Setting battery usage to Unrestricted and locking the app in recents helps keep it alive.
