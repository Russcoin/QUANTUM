# QUANTUM v0.1

QUANTUM is an Android voice-assistant prototype using Android speech recognition, text-to-speech and Android intents.

## Features
- Russian voice input and spoken responses.
- Open YouTube, search the web, open Android settings and search for weather.
- Open the system dialer or SMS app; the user confirms calls and sends.
- No background listening. The microphone is activated only by tapping the button.

## Build
GitHub Actions builds a debug APK and uploads it as an artifact. Requirements: JDK 17, Android SDK 35, Gradle 8.9.

## Limitations
This is a v0.1 prototype, not an OS-level assistant. Speech recognition depends on the device's recognition service and may require internet. The app never silently places calls or sends messages.
