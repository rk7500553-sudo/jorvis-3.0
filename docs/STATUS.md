# Status — 2026-12-12

## Implemented in repository
- Native Gradle/Kotlin/Compose Android app scaffold
- Basic chat screen with in-memory conversation
- Google Gemini generateContent API only; no OpenAI provider code or settings
- Gemini API key encrypted using Android Keystore AES-GCM
- Gemini model setting (default: gemini-2.5-flash)
- GitHub Releases update checker and APK download/install flow
- Android FileProvider for safely handing downloaded APK to package installer
- Optional accessibility-service declaration and settings shortcut
- Basic unit test and GitHub Actions debug build workflow

## Update distribution requirements
- Publish a GitHub Release with an APK asset.
- APK must use the same Android signing certificate as the installed app; otherwise Android will reject the update.
- For reliable releases, configure a persistent release keystore and GitHub Actions secrets before distributing update APKs.
- Android requires the user to approve installation and may require enabling "Install unknown apps" for JORVIS.

## Not implemented
- Persistent chat history, streaming, voice input/output
- Floating bubble, app launching and screen interaction
- Approval cards, policy engine and action audit log
- Notification rules, routines, browser and file workspace
- Provider OAuth/CLI integrations, local models and multi-agent teams
- In-app APK builder

A GitHub Actions build must pass and an APK must be tested on a physical Android device before calling this release verified.
