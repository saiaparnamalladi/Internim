# Interim — Focus Timer App

A minimal Android timer app that alternates between study and break sessions, running continuously in the background even when the screen is off.

## Features
- Customisable study duration (1–120 minutes)
- Customisable break duration (1–60 minutes)
- Foreground service so the timer never stops when screen is off or you switch apps
- Alarm sound at the end of each phase
- Persistent notification showing countdown
- One tap to end the session

## Project Structure

```
Interim/
├── app/
│   ├── src/main/
│   │   ├── java/com/interim/
│   │   │   ├── MainActivity.kt       ← UI logic
│   │   │   └── TimerService.kt       ← Background timer + alarm
│   │   ├── res/
│   │   │   ├── layout/activity_main.xml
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

### Step 6 — Grant notification permission (Android 13+)
- On first launch, Android will ask for notification permission
- Allow it — this is needed for the foreground timer notification

## How It Works

1. Set your study duration and break duration using the number pickers
2. Press **Start** — the study countdown begins
3. When study time ends, an alarm plays and the break timer starts
4. When break time ends, the alarm plays again and study resumes
5. This loop continues until you press **End Session**
6. The timer keeps running even when the screen is off or you use other apps

## Alarm Sound
The app uses your phone's default alarm ringtone. No custom sound file is needed.

## Customisation
- Study time: 1 to 120 minutes
- Break time: 1 to 60 minutes
