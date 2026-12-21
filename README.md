# @egym/capacitor-nfc-pass-wallet

Capacitor plugin for EGYM NFC pass wallet integration on iOS and Android.

This package bundles its native implementations, so partner apps do not need separate iOS or Android wrapper libraries for the wallet flows exposed here.

Supported Capacitor versions are 7 and 8. Development requires Node.js 22 or newer; CI and releases use the Node.js version pinned in `.nvmrc`.

## Installation

### Option 1: Install from npm

```bash
npm install @egym/capacitor-nfc-pass-wallet
npx cap sync
```

### Option 2: Vendor via git submodule

If your host projects do not use npm, `npx`, or the Capacitor CLI, you can vendor this repository into your app and wire the native package directly.

Add the plugin repository as a submodule:

```bash
git submodule add https://github.com/egym/lib-capacitor-nfc-pass-wallet.git vendor/lib-capacitor-nfc-pass-wallet
git submodule update --init --recursive
```

Then integrate the native package from the checked-out submodule.

For iOS with CocoaPods, add the local pod in your `Podfile`:

```ruby
pod 'CapacitorNFCPassWallet', :path => '../vendor/lib-capacitor-nfc-pass-wallet'
```

If you prefer Swift Package Manager, add `vendor/lib-capacitor-nfc-pass-wallet` as a local package in Xcode and link the `EgymCapacitorNfcPassWallet` product.

For Android, include the local Gradle module from the submodule checkout.

In `settings.gradle`:

```groovy
include ':capacitor-nfc-pass-wallet'
project(':capacitor-nfc-pass-wallet').projectDir = new File(settingsDir, '../vendor/lib-capacitor-nfc-pass-wallet/android')
```

In your app module `build.gradle`:

```groovy
dependencies {
		implementation project(':capacitor-nfc-pass-wallet')
}
```

Adjust the relative paths to match your repository layout.

When updating the plugin later, pull the new submodule revision first, then rerun your normal native dependency refresh steps such as `pod install` or Gradle sync.

## Import

If your app consumes the plugin through a JavaScript package dependency, import it from the package name:

```ts
import { CapacitorNFCPassWallet } from "@egym/capacitor-nfc-pass-wallet";
```

## API

The plugin exposes three methods:

- `savePassToWallet`
- `readPassFromWallet`
- `isWalletAvailable`

`isWalletAvailable()` and `readPassFromWallet()` both resolve to objects with a boolean `result` property.

```ts
type SavePassToWalletOptions = {
  iosPkPassBase64?: string;
  androidPassJwt?: string;
  saveToGooglePayUrl?: string;
  googlePayJwt?: string;
};

type ReadPassFromWalletOptions = {
  iosPkPassBase64?: string;
};

type WalletAvailabilityResult = {
  result: boolean;
};

type ReadPassFromWalletResult = {
  result: boolean;
};
```

### `isWalletAvailable()`

Use this before showing wallet actions in the UI.

On iOS, this reports whether adding passes is supported, not whether an existing pass can be opened. Use `readPassFromWallet()` to determine whether to show a "Go to Apple Wallet" action for an existing pass, even if adding passes is unavailable.

```ts
const availability = await CapacitorNFCPassWallet.isWalletAvailable();

if (availability.result) {
  // show wallet CTA
}
```

### `savePassToWallet(options)`

On iOS, pass the Base64-encoded `.pkpass` payload via `iosPkPassBase64`.

If the pass is already in Apple Wallet, this opens its Wallet URL instead of presenting the add sheet. If the decoded pass has no URL, the plugin looks up the installed pass by its pass type identifier and serial number. The promise resolves when iOS reports that the URL was opened, or rejects with `NATIVE_ERROR` if no URL is available or opening fails; it never falls back to the add sheet for an existing pass.

For a missing pass, this presents the native add sheet and resolves when presentation completes, not when the user finishes adding the pass.

```ts
await CapacitorNFCPassWallet.savePassToWallet({
  iosPkPassBase64,
});
```

On Android, prefer `googlePayJwt` when available. `saveToGooglePayUrl` is also supported, and `androidPassJwt` remains available temporarily for backward compatibility.

On Android, `savePassToWallet()` returns `Promise<void>` and waits for [Google Wallet's result](https://developers.google.com/wallet/generic/android). It resolves without a value only when Wallet confirms the save. It rejects with `error.code` set to `USER_CANCELED` if the user cancels, `INVALID_PAYLOAD` if the JWT is missing, or `NATIVE_ERROR` if the launch or save fails. A second save while the first is pending rejects with `NATIVE_ERROR`. The error message starts with the code and includes Wallet's error details when available.

This result covers only the current save. It cannot tell you if the pass was already present or if the user removes it later.

```ts
await CapacitorNFCPassWallet.savePassToWallet({
  googlePayJwt,
  saveToGooglePayUrl,
  androidPassJwt,
});
```

Android payload precedence is:

1. `googlePayJwt`
2. `saveToGooglePayUrl`
3. `androidPassJwt`

### `readPassFromWallet(options)`

This is supported on iOS only and returns whether the pass is already present in Apple Wallet.

```ts
const passState = await CapacitorNFCPassWallet.readPassFromWallet({
  iosPkPassBase64,
});

if (passState.result) {
  // pass already exists in Apple Wallet
}
```

On Android, `readPassFromWallet()` is intentionally unsupported and rejects with `NOT_SUPPORTED`.

## Typical Integration Flow

```ts
const availability = await CapacitorNFCPassWallet.isWalletAvailable();

if (platform === "ios") {
  const existingPass = await CapacitorNFCPassWallet.readPassFromWallet({
    iosPkPassBase64,
  });

  // Use "Go to Apple Wallet" for an existing pass, otherwise "Add to Apple Wallet".
  if (existingPass.result || availability.result) {
    await CapacitorNFCPassWallet.savePassToWallet({ iosPkPassBase64 });
  }
}

if (platform === "android" && availability.result) {
  await CapacitorNFCPassWallet.savePassToWallet({
    googlePayJwt,
    saveToGooglePayUrl,
    androidPassJwt,
  });
}
```

## Platform Notes

- iOS availability is based on whether the app can present the Apple Wallet add flow; it does not gate opening an existing pass
- iOS `savePassToWallet()` requires an available pass library, opens Wallet for an existing pass, and checks add-pass support only before presenting the add sheet for a missing pass
- iOS Wallet navigation must be verified in a host app on a real device with the relevant Wallet pass entitlements
- Android hosts must update the native plugin, not just the JavaScript package. The plugin includes its own `WalletSaveActivity` and uses Capacitor's activity callback. Hosts do not need to forward `onActivityResult()` to the plugin.
- Android `readPassFromWallet()` is not supported by Google Wallet APIs

## Errors

The plugin can reject with these error codes:

- `UNAVAILABLE`
- `INVALID_PAYLOAD`
- `NOT_SUPPORTED`
- `USER_CANCELED`
- `NATIVE_ERROR`

## Development

### Local Build

```bash
npm install
npm run build
npm run build:android
npm run build:ios
```

### Local Android Toolchain via `devenv`

To avoid relying on a system-wide Android SDK, this repo supports a project-local Android toolchain via `devenv`.

```bash
devenv shell
cd android
./gradlew assemble
./gradlew test
```

- `devenv` provisions Java and the Android SDK for this project
- `ANDROID_HOME` and `ANDROID_SDK_ROOT` are set in the shell
- the checked-in Gradle wrapper pins the build tool version
- The Android implementation lives in `android`
- Android consumers inherit AppCompat because Capacitor's bridge exposes `AppCompatActivity`, plus `play-services-pay`; the unused AndroidX Core dependency is intentionally omitted
- Android CI builds and tests the plugin in host projects using AGP 8.13.0 / Gradle 8.14.6 and AGP 9.3.1 / Gradle 9.7.0, with both supported Capacitor versions. The plugin's standalone build retains AGP 8.
- Release minification remains disabled. The default ProGuard configuration uses `proguard-android-optimize.txt`, which is accepted by both AGP 8 and 9.

To run the host compatibility check with a matching Gradle installation and JDK 21:

```bash
CAPACITOR_VERSION=8.4.2 gradle --no-daemon -p scripts/android-compatibility -PagpVersion=9.3.1 :nfc-pass-wallet:assemble :nfc-pass-wallet:test
```

### Local iOS Validation

The iOS implementation is distributed through the root podspec.

```bash
pod lib lint CapacitorNFCPassWallet.podspec --allow-warnings
```

### Release Automation

GitHub Actions workflows in `.github/workflows` cover:

- GitHub release and tag creation via `release-github.yml`
- npm publication via `publish-npm.yml`

Release PR preparation is maintainer-driven via `npm run release:prepare`.

### Publish a New Version

This repository uses Changesets for versioning.

1. Create a changeset:

```bash
npx changeset
```

2. Commit the generated `.changeset/*.md` file together with your code changes.
3. Merge the change into `main`.
4. Run `npm run release:prepare` from a clean checkout.
5. Merge the release PR.
6. Optionally run `release-github.yml` to create the semver Git tag and GitHub Release.
7. Run `publish-npm.yml`.

Release tags are the plain package version (for example, `0.4.0`) so CocoaPods and Swift Package Manager resolve the same release. The release prep command resets `chore/release-package` from `origin/main`, applies pending changesets, refreshes the lockfile, force-pushes the branch, and creates the release PR with `gh` when available. If `gh` is not installed, it prints the exact PR command to run manually.

If there are no pending changesets or prerelease exit to apply, release preparation exits successfully without creating or pushing a release commit.
