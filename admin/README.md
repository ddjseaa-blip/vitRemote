# AppPilot Firebase Admin

This is the cloud dashboard for **the four AppPilot features only**. It does not replace or modify the original vitRemote local HTTPS/PIN controller.

## Automatic device connection

1. Install the vitRemote APK built from this project.
2. Open vitRemote and enable its Accessibility Service in Android Settings.
3. Keep the phone online. When the service connects, it registers a persistent random device ID in Realtime Database and uploads the launchable-app list.
4. Open this admin page from a web host (for example, your own HTTPS static site). The device appears automatically; no PIN or pairing code is used.
5. Select the device. Choose a separate installed app for Feature 1, Feature 2, Feature 3 and Feature 4, then save. Feature 4 has a separate per-device ON/OFF switch.

Feature 1 watches its own selected package and opens the in-app AppPilot Activity. Feature 2 commands are restricted to its own selected package being foreground. Feature 3 OPEN uses its own selected package; CLOSE returns to Home and does not force-stop the app. Feature 4 uses a transparent accessibility overlay to block physical touches only while its selected app is foreground. Remote injected gestures temporarily release the overlay. Power-key blocking is not implemented; Home/Back/Recents key filtering is best-effort; gesture navigation may bypass it. Hold Volume Up + Volume Down together on the phone for a local emergency release.

## Database layout

- `apppilot/devices/{deviceId}` — device status, installed package list, four package targets, and `feature4Enabled`
- `apppilot/commands/{deviceId}/{commandId}` — queued remote commands
- `apppilot/results/{deviceId}/{commandId}` — command results

The Android app uses the Realtime Database URL configured in `AppPilotFirebaseBridge.kt`. `google-services.json` is in `app/` and the Google Services Gradle plugin plus Firebase Realtime Database SDK are enabled.

## IMPORTANT: no-login mode and database rules

This build deliberately does **not** use Firebase Authentication, anonymous authentication, a pairing code, or the vitRemote PIN for AppPilot. Therefore, Firebase Security Rules must permit unauthenticated read/write access to the `apppilot` branch for the device and browser to communicate. Firebase rules cannot securely distinguish your admin browser from another unauthenticated visitor. If you publish open rules, anyone who discovers this database path may read device metadata and issue commands to connected devices.

Do not use this configuration for private, sensitive, or unattended devices, and do not publish the admin page publicly. Keep this as a temporary test setup. The project does not change your Firebase Security Rules automatically. If your current rules deny unauthenticated access, the admin page and device will show permission errors until you choose a security model.

A secure production design needs an authenticated admin or a trusted server that validates admin commands; a static password embedded in this HTML file is not secure.

## Screen sharing and original vitRemote connection

Screen capture still requires the Android MediaProjection approval dialog. AppPilot Firebase does not silently grant screen capture. The original vitRemote remote-control features continue using their existing local HTTPS/PIN connection and are not routed through Firebase.

### Optional temporary test rules (public access warning)

Only if you knowingly accept the risk above, the following Realtime Database rules allow the no-login AppPilot branch while leaving other root paths denied:

```json
{
  "rules": {
    ".read": false,
    ".write": false,
    "apppilot": {
      ".read": true,
      ".write": true
    }
  }
}
```

Publishing these rules makes the entire `apppilot` branch publicly readable and writable. They are for a short-lived test only, not a secure production configuration. Do not paste them if you are not comfortable with that exposure.
