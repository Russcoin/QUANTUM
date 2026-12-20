# QUANTUM 2.0

QUANTUM is an Android voice-assistant prototype with a redesigned dark interface, Russian speech input and spoken responses.

## v2.0
- Redesigned interface and quick-command controls.
- Voice commands and typed-command fallback.
- Opens YouTube, browser, maps, camera, music and Android settings.
- Searches the web and weather; tells the current time and date.
- Opens the system dialer and SMS composer; the user confirms calls and sends.
- Microphone is activated only after the user taps the microphone button.

## Build
GitHub Actions builds a debug APK and uploads it as an artifact. Requirements: JDK 17, Android SDK 35, Gradle 8.9.

## Limitations and privacy
This is still an on-device Android app prototype, not a system-level assistant or a full conversational AI. Android's SpeechRecognizer may stream audio to a recognition service and is not intended for always-on continuous recognition. QUANTUM does not listen in the background. AI dialogue, wake-word detection, secure backend, and deeper phone-control integrations are future development stages.
