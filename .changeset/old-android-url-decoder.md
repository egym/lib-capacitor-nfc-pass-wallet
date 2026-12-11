---
"@egym/capacitor-nfc-pass-wallet": patch
---

Fix BMACG-1112: stop the Android crash in `savePassToWallet()` on Android 7 to 12 (API 24 to 32) when the JWT comes from the `jwt` query parameter of `saveToGooglePayUrl` or `androidPassJwt`. The plugin now uses a URL decoder method that exists on every supported Android version, with the same UTF-8 decoding.
