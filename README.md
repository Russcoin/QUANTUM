# QUANTUM 2.0 — Android assistant prototype

QUANTUM is an Android voice assistant prototype with foreground wake-word listening and an OpenAI-compatible answer engine.

## Current implementation
- Russian wake phrase detection for "Квантум" using Android SpeechRecognizer.
- Foreground microphone service; the user starts it while the app is visible.
- Spoken AI answers through Android TextToSpeech.
- OpenAI Chat Completions integration using the user's own API key.
- Existing tap-to-speak commands remain available.

## First-run setup
1. Install the APK and open QUANTUM.
2. Grant microphone permission.
3. Add an OpenAI API key in the app and save it. A ChatGPT subscription does not include API usage or an API key.
4. Tap "ВКЛЮЧИТЬ «КВАНТУМ»". The foreground service remains active after leaving the app while Android allows it.
5. Say "Квантум", wait for "Слушаю", then ask a question.

## Android limitations and privacy
- Android requires a foreground-service notification for continuous microphone access. The system microphone privacy indicator cannot be hidden by an app.
- The user must start microphone listening from the visible app. Force-stop, revoked permissions, battery restrictions, or some device vendor power managers can stop it.
- SpeechRecognizer availability and quality depend on the device's speech-recognition provider and network configuration.
- This is not an OS-level privileged assistant. Reliable app launching/control from every screen requires additional Android Accessibility integration and explicit user enablement.
- API keys stored by this prototype are kept in app preferences; a production release should move provider credentials to a secured backend rather than ship a shared secret in the APK.
- Calls and messages should require confirmation; the assistant must not silently perform sensitive actions.

## Build
GitHub Actions builds a debug APK with JDK 17, Android SDK 35 and Gradle 8.9.
