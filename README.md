# QUANTUM 3.0 — Android voice assistant foundation

QUANTUM is an Android voice assistant prototype with wake-word listening, shared voice command routing, spoken AI answers, and bounded conversation context.

## Current implementation
- Russian wake phrase detection for "Квантум" using Android SpeechRecognizer.
- Foreground microphone service; the user starts it while the app is visible.
- Shared command router for wake-word and tap-to-speak modes.
- Voice commands for YouTube, Android Settings, opening the dialer, and composing SMS.
- Calls and SMS open Android system UI and require the user to confirm.
- OpenAI Chat Completions integration using the user's own API key.
- Local conversation context retains up to the last 12 user/assistant messages.
- Spoken AI answers through Android TextToSpeech.
- More informative API errors for invalid keys, quota limits, and access restrictions.

## First-run setup
1. Install QUANTUM and grant microphone permission.
2. Add an OpenAI API key in the app and save it. A ChatGPT subscription does not include API usage or an API key.
3. Tap "ВКЛЮЧИТЬ «КВАНТУМ»".
4. Say "Квантум", wait for "Слушаю", then give a command or ask a question.

## Android limitations and privacy
- Android requires a foreground-service notification for continuous microphone access. The system microphone privacy indicator cannot be hidden by an app.
- The user must start microphone listening from the visible app. Force-stop, revoked permissions, battery restrictions, or some device vendor power managers can stop it.
- SpeechRecognizer availability and quality depend on the device's speech-recognition provider and network configuration.
- This is not an OS-level privileged assistant. Full cross-app control requires additional Android Accessibility integration and explicit user enablement.
- API keys are stored in app preferences in this prototype. A production release should use a secured backend rather than ship provider credentials in the APK.
- Conversation history is stored locally on the device and is limited to the most recent 12 user/assistant messages. It can be cleared programmatically through QuantumAI.clearConversation; a user-facing control is planned.
- This version does not yet provide web search, persistent personal memory, or unrestricted app control.

## Build
GitHub Actions builds a debug APK with JDK 17, Android SDK 35 and Gradle 8.9.
