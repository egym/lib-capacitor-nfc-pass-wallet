---
"@egym/capacitor-nfc-pass-wallet": patch
---

On Android, `savePassToWallet()` now waits for Google Wallet to confirm the save. It rejects with `USER_CANCELED` on cancellation or `NATIVE_ERROR` on failure instead of reporting success when Wallet opens.
