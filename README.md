# MyGenie NFC Reader

Minimal Android app that reads NFC/RFID cards and forwards their UIDs to the [MyGenie POS](https://github.com/parth-mygenie) RFID bridge over a USB ADB tunnel.

## How it works

```
NFC Card tap
    → Android NFC (foreground dispatch)
    → HTTP POST  {"uid": "04AB12CD..."} → localhost:8765
    → ADB reverse tunnel (USB cable)
    → Python bridge on Linux (port 8765)
    → WebSocket broadcast → React POS in Firefox
    → Laravel RFID lookup → auto-fill CustomerModal
```

## Prerequisites

- Galaxy S10 (or any Android 8.0+ phone with NFC)
- USB cable to Linux machine
- USB Debugging enabled on the phone
- ADB installed on Linux (`sudo pacman -S android-tools` or `apt install adb`)

## One-time Linux setup

```bash
# Confirm phone is detected
adb devices

# Create the USB tunnel (run before each session)
adb reverse tcp:8765 tcp:8765
```

## Build the APK

1. Clone this repo on a machine with **Android Studio** (Hedgehog or later)
2. Open the project folder in Android Studio
3. Let Gradle sync finish
4. **Build → Build Bundle(s) / APK(s) → Build APK(s)**
5. APK is at `app/build/outputs/apk/debug/app-debug.apk`

## Install on the phone

```bash
# Via ADB from Linux (phone USB-connected, debugging on)
adb install app-debug.apk
```

Or copy to phone storage and install manually (allow "Install from unknown sources" in Settings).

## Usage

1. Keep the **MyGenie NFC Reader** app open on the phone (screen on)
2. The bridge URL defaults to `http://localhost:8765/api/rfid/scan` — change it in the app if needed
3. Tap any NFC/RFID card to the back of the phone
4. The app shows the UID and POST result
5. The POS (Firefox on Linux) auto-fills the customer fields

## Bridge URL

`localhost:8765` on the phone reaches your Linux machine thanks to `adb reverse`.  
No Wi-Fi, no IP addresses — just the USB cable.
