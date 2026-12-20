# QUANTUM 3.0 — Product direction

## Product promise
A voice-first Android assistant that understands natural language, performs useful device actions, and explains clearly what it can and cannot do.

## Experience principles
- Voice-first, with text as an accessible fallback.
- One primary action on the home screen: speak.
- Clear states: Ready, Listening, Processing, Completed, Needs permission, Error.
- High contrast, large touch targets, readable Russian labels, short explanations.
- Sensitive actions remain under explicit user control.

## Visual identity
- Midnight navy background: #071321
- Deep blue surfaces: #102338
- Electric cyan accent: #55D9FF
- Soft secondary text: #91A9BC
- Mint status: #6CE3B0
- Mark: concentric orbital rings and a luminous central star; geometric, legible at small launcher sizes.

## Roadmap
1. Brand and usability foundation: launcher icon, coherent typography/colors, simplified home screen.
2. Voice reliability: explicit listening state, robust errors, configurable wake phrase, battery-aware service.
3. Intent engine: normalized commands, app discovery, disambiguation, multi-step tasks.
4. Integrations: calendar, messages, maps, media, web search, weather; permission-gated.
5. Privacy and trust: visible microphone status, local settings, clear retention behavior, safe confirmation for calls/messages/payments.
6. Quality: automated tests, device matrix, accessibility, performance, release signing and distribution.

## Platform constraints
Android does not allow an ordinary app to silently control every app or bypass user consent. Background microphone operation depends on foreground-service rules, permissions, device vendor behavior, and battery settings. QUANTUM must never claim universal control where Android does not expose a supported API.
