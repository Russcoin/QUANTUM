# QUANTUM 2.4.0

QUANTUM is an Android voice-assistant prototype with a redesigned dark interface, Russian speech input and spoken responses.

## v2.1.0
- Can request Android's default digital-assistant role through the system confirmation dialog.
- Handles Android `ACTION_ASSIST` and starts voice recognition when invoked as the assistant.
- The app can be selected as the assistant on supported Android devices.
- A custom always-on wake phrase ("Квантум") is not implemented yet; it requires a proper `VoiceInteractionService`/hotword implementation and device support.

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
This is an Android assistant prototype. The default-assistant role allows system assistant invocation, but does not itself provide a custom always-on wake phrase. Android restricts background microphone access; the "Квантум" hotword needs a dedicated VoiceInteractionService/hotword implementation and must be tested on the target device. SpeechRecognizer may use the device's configured recognition service. AI dialogue, secure backend, and deeper app integrations remain future stages.


## v2.4.0 — free AI dialogue
- Connects the Android chat to a separate Cloudflare Worker backend.
- Uses Cloudflare Workers AI model GLM-4.7-Flash through the AI binding.
- Conversation context is kept in memory for the current app session.
- The app can still run local phone commands without the AI backend.
- The API key is stored in Android private app preferences and sent only to the configured HTTPS Worker; it is not committed to this repository.
- Unknown natural-language requests are sent to the AI backend instead of automatically opening Google Search.

Backend source and phone-based setup guide: `backend/cloudflare-worker/`.

The backend must be deployed by the account owner and requires a Cloudflare Workers AI binding plus a secret named `QUANTUM_ACCESS_KEY`. The free Workers AI allowance is limited and may be exhausted; availability and model quotas are controlled by Cloudflare. The app does not include a paid OpenAI API dependency.
