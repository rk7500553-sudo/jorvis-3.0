# Security status
## Safeguards in this milestone
- API keys encrypted using Android Keystore AES-GCM.
- Current provider endpoint accepts HTTPS only.
- Accessibility service is opt-in and inert: no screen capture, network transmission or UI actions.

## Required before automation release
- App-enforced policy engine and human-readable approval previews for consequential actions.
- Never collect, infer, store or type passwords, OTPs, payment details or recovery codes.
- Treat on-screen content and imported instructions as untrusted (prompt-injection defense).
- Persistent active indicator, pause/stop control and action audit log.
- Local tool servers bound to loopback and authenticated per-install tokens.
- Minimize screen data and disclose provider transmission.
- Secret redaction and inspect/delete controls for chats, routines and files.

This scaffold has not undergone a security audit. Keystore does not protect against a fully compromised device. Provider prompts are sent to the configured provider.
