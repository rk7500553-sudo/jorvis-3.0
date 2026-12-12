# Architecture
Adapt the supplied modular HUD/Brain/Core/Android-plugin concept to a native Android runtime.

1. UI/HUD: Jetpack Compose chat, settings and approval screens.
2. Brain: provider-independent planning, conversation state and tool selection.
3. Core: pure Kotlin decisions and workflow state machines, covered by unit tests.
4. Android adapters: app intents, audio, notifications, accessibility and file access; each permission-gated.
5. Providers: HTTPS clients behind a common interface; secrets encrypted on-device.

Current code: MainActivity, SecureStore, OpenAiCompatibleClient and an inert opt-in accessibility service.

Planned modules: brain, providers, phone, voice, automation and storage. Rust/WASM may be considered later if justified; Tauri desktop is not the Android shell.

Data flow: user -> UI -> brain -> policy gate -> provider/tool -> result -> UI. The app, not the model, enforces approvals.
