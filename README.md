# JORVIS 3.0

A privacy-first, modular native Android AI assistant.

## Foundation in this milestone
- Kotlin + Jetpack Compose Android app
- Chat interface and OpenAI-compatible HTTPS provider settings
- API key encryption with Android Keystore AES-GCM
- Optional accessibility-service shell (no screen reading or actions yet)
- GitHub Actions build and unit-test workflow
- Architecture, status, testing, security and roadmap documents

This is an early foundation, not a feature-complete autonomous assistant. Voice, floating bubble, app control, approval cards, notifications, routines, browser, files, local models and multi-agent support are planned in gated phases.

## Build
Use JDK 17, Android SDK Platform 35 and Gradle 8.9 or newer. Run `gradle assembleDebug` and `gradle testDebugUnitTest`.

Configure your own HTTPS OpenAI-compatible Chat Completions endpoint, model and API key in Settings. Keys are encrypted locally. Never commit secrets.

Accessibility is optional and user-enabled. Consequential actions must require explicit approval. See [docs/SECURITY.md](docs/SECURITY.md).
