# Interim — Focus Timer App

A minimal Android timer app that alternates between study and break sessions, running continuously in the background even when the screen is off.

## Features
- Customisable study duration (1–120 minutes)
- Customisable break duration (1–60 minutes)
- Foreground service so the timer never stops when screen is off or you switch apps
- Custom alarm sound — pick any ringtone, notification, or alarm tone from your device
- Vibration alert on phase change, with on/off toggle
- Persistent notification showing live countdown with a quick End button
- All settings saved between sessions (durations, ringtone, vibration preference)
- One tap to end the session

## Project Structure

```
Interim/
├── app/
│   ├── src/main/
│   │   ├── java/com/interim/
│   │   │   ├── MainActivity.kt       ← UI logic, settings, ringtone picker
│   │   │   └── TimerService.kt       ← Background timer, alarm, vibration
│   │   ├── res/
│   │   │   ├── layout/activity_main.xml
│   │   │   ├── drawable/             ← card_bg, btn_primary, btn_secondary, btn_outline
│   │   │   ├── values/colors.xml
│   │   │   ├── values/strings.xml
│   │   │   └── values/themes.xml
│   │   └── AndroidManifest.xml
│   └── build.gradle
├── build.gradle
├── settings.gradle
└── gradle.properties
```

## How to Run (Android Studio + USB Debugging)

### Step 1 — Open the project
1. Open **Android Studio**
2. Click **File → Open** and select the `Interim` folder

### Step 2 — Sync Gradle
- Android Studio will prompt you to sync Gradle. Click **Sync Now**.
- Wait for it to finish downloading dependencies.

### Step 3 — Enable USB Debugging on your phone
1. Go to **Settings → About Phone**
2. Tap **Build Number** 7 times to unlock Developer Options
3. Go to **Settings → Developer Options**
4. Enable **USB Debugging**

### Step 4 — Connect your phone
1. Connect your phone via USB
2. Accept the "Allow USB Debugging" prompt on your phone
3. Your device should appear in Android Studio's device dropdown (top toolbar)

### Step 5 — Run the app
- Click the green **Run ▶** button (or press `Shift+F10`)
- Android Studio will build and install the app on your phone

### Step 6 — Grant permissions (Android 13+)
- On first launch, Android will ask for notification permission
- Allow it — this is needed for the foreground timer notification to stay alive

## How It Works

1. Set your study and break durations using the number pickers
2. Choose an alarm sound by tapping **Change** next to "Alarm sound" — picks from your device's full ringtone library
3. Toggle **Vibration** on or off as preferred
4. Press **Start** — the study countdown begins
5. When study time ends, the alarm plays (and vibrates if enabled), then the break timer starts automatically
6. When break time ends, the alarm sounds again and the study timer restarts
7. This loop continues until you press **End Session**
8. The timer keeps running even when the screen is off or you switch to another app

## Permissions Used
| Permission | Reason |
|---|---|
| `FOREGROUND_SERVICE` | Keeps the timer alive in the background |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Required for foreground services that play audio |
| `POST_NOTIFICATIONS` | Shows the live countdown notification |
| `WAKE_LOCK` | Prevents the timer from sleeping |
| `VIBRATE` | Powers the vibration alert |

## Customisation
- Study time: 1 to 120 minutes
- Break time: 1 to 60 minutes
- Alarm sound: any ringtone, alarm, or notification tone on your device
- Vibration: on or off