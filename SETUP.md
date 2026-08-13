# BEATX Bootstrap — Setup

This locks the device to **only** the BEATX patient app (package `com.beatx.patient`,
change the `val beatxPackage = ...` line in [`app/build.gradle.kts`](app/build.gradle.kts)
before building — it flows to both the manifest and code).
USB debugging stays enabled so you can always recover.

## One-time provisioning (per device)

**1. Factory reset the device.** Required — Device Owner can only be set when no
   Google/work account exists on the device. Wipe → restart.

**2. Skip Google sign-in during OOBE.** Tap "Skip" on every account prompt.
   If the device forces you, the only fix is another wipe.

**3. Enable Developer Options + USB debugging.**
   Settings → About → tap *Build number* 7×. Then Settings → Developer options → USB debugging ON.

**4. Connect to PC, accept the RSA prompt.**

**5. Build and install Bootstrap.**
   From `Bootstrap app/`:
   ```
   gradlew assembleRelease
   adb install app\build\outputs\apk\release\app-release-unsigned.apk
   ```
   (Use `assembleDebug` if you don't have signing configured.)

**6. Install the BEATX patient app.**
   ```
   adb install beatx.apk
   ```
   Or install it later — Bootstrap will show a fallback screen until it's present.

**7. Promote Bootstrap to Device Owner.** This is the one command that does the lockdown:
   ```
   adb shell dpm set-device-owner com.beatx.bootstrap/.BootstrapAdminReceiver
   ```
   Expected output: `Success: Device owner set to ...`
   If you see `not allowed because there are already several users on the device`, you
   skipped step 2 — factory reset and try again.

**8. Reboot.**
   ```
   adb reboot
   ```
   Device boots straight into BEATX. Home/back/recents can't escape. Status bar is gone.

## What's blocked

Factory reset, safe boot, adding users, installing/uninstalling apps, VPN config,
modifying accounts, airplane mode, NFC beam, status bar, recents, and HOME-to-launcher.

## What's NOT blocked (on purpose)

- **USB debugging** — kept on so you can always pull the device out of kiosk.
- **MTP file transfer** — kept on so you can side-load new BEATX builds.
- **Wi-Fi selection** — currently blocked; comment out `DISALLOW_CONFIG_WIFI` in
  [`KioskPolicy.kt`](app/src/main/java/com/beatx/bootstrap/KioskPolicy.kt) if patients
  need to pick a network themselves.

## Rescue / exit kiosk

USB debugging is on, so:

```
adb shell dpm remove-active-admin com.beatx.bootstrap/.BootstrapAdminReceiver
adb uninstall com.beatx.bootstrap
adb reboot
```

If the device won't even let you do that (e.g. screen frozen), hold power → factory
reset from recovery (volume + power on most Android tablets). DISALLOW_FACTORY_RESET
is a *settings*-level block, not a *recovery*-level one — recovery wipe always works.

## Updating BEATX later — Over-The-Air (OTA)

Bootstrap polls a JSON manifest every ~6 hours and silently installs any newer BEATX
version. No user prompt, no Play Store, no Google account.

### One-time setup of the update server

You need an HTTPS host for two files: the manifest JSON and the APK. Firebase Storage
is free for this scale and works fine. So does S3, GitHub Releases, or any static host.

**a. Pick a host and upload your APK.** Example (Firebase Storage):
   ```
   gs://your-bucket/beatx/beatx-1.2.3.apk
   ```

**b. Compute the SHA-256 of the APK** (this is non-negotiable — without it, anyone
   who can MITM your DNS could push malware to every device):
   ```
   certutil -hashfile beatx-1.2.3.apk SHA256
   ```
   (Linux/macOS: `shasum -a 256 beatx-1.2.3.apk`)

**c. Create `latest.json`** with this exact schema:
   ```json
   {
     "versionCode": 5,
     "versionName": "1.2.3",
     "apkUrl": "https://firebasestorage.googleapis.com/.../beatx-1.2.3.apk?alt=media",
     "sha256": "abc123def456..."
   }
   ```
   `versionCode` must be a long. It must match the BEATX APK's `versionCode` (the
   integer one in `build.gradle.kts`, not `versionName`).

**d. Upload `latest.json` to the same host.** Note the public URL.

**e. Edit [`Config.kt`](app/src/main/java/com/beatx/bootstrap/Config.kt) and set
   `UPDATE_MANIFEST_URL` to that JSON URL.** Then rebuild Bootstrap and re-install
   it on the device:
   ```
   gradlew assembleRelease
   adb install -r app\build\outputs\apk\release\app-release-unsigned.apk
   ```

### Shipping each new BEATX release

1. Bump `versionCode` in your BEATX build.gradle.kts and build the new APK.
2. Upload it to the host (give it a versioned filename — don't overwrite the old one,
   in case you need to roll back).
3. Compute the new SHA-256.
4. Update `latest.json` with the new `versionCode`, `apkUrl`, and `sha256`.

Within 6 hours every device picks it up and installs silently. To force an immediate
update on a test device:
```
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p com.beatx.bootstrap
```
(or just reboot the device).

### Manual update (during development)

You can always side-load directly while developing — USB debug is on:
```
adb install -r beatx.apk
```

### Firebase Storage rules (if you use Firebase)

Make the manifest + APK publicly readable but only you can write:
```
match /beatx/{file} {
  allow read: if true;
  allow write: if request.auth.token.admin == true;
}
```
