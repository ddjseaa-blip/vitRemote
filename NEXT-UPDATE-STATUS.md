# vitRemote next update — implementation and verification status

This package is based on the uploaded `vitRemote-main` source archive. Existing Android services, local WebSocket/HTTPS server, PIN handling, MediaProjection capture service, and remote gesture pipeline have been retained.

## Changes in this update

- Added per-device, per-package Feature 1 website URL editing in `admin/index.html`.
- Added Firebase Realtime Database website override syncing in `AppPilotFirebaseBridge.kt` and local caching in `AppPilotPrefs.kt`.
- Added URL override precedence in `AppPilotWebsiteConfig.kt`; the existing Kotlin map remains the fallback.
- Expanded Feature 2 command handling to include TYPE, SWIPE, LONG_PRESS, BACK, HOME, RECENTS, NOTIFICATIONS, and QUICK_SETTINGS, in addition to OPEN/CLOSE/FIND/TAP/SCROLL/WAIT/SCRAPE.
- Added corresponding Feature 2 buttons in AppPilot Admin.
- Added Full Screen and Compact Preview controls to the original local controller page.
- Added an optional embedded view of the original local HTTPS/PIN controller in AppPilot Admin. It requires a reachable phone HTTPS URL and does not turn the local server into Firebase video transport.
- Kept Feature 4's physical touch shield independent of remote gesture dispatch; remote gestures are queued with the shield temporarily made non-touchable.

## Important limitations

- This update does **not** implement WebRTC/TURN cloud video transport. Firebase continues to carry AppPilot commands/settings/results; the Admin embedded controller uses the existing local HTTPS/PIN server. It therefore requires local network reachability.
- Feature 4 Home/Back/Recents filtering remains best-effort for key events. Android gesture navigation can bypass an AccessibilityService. Reliable kiosk-level navigation restriction requires Device Owner / Lock Task provisioning and device-side setup; it is not enabled automatically here.
- The original MediaProjection/H.264 capture implementation was preserved, not proven repaired by this source-only update. A live phone test is required to confirm the stream no longer remains at “Starting stream…”.
- No browser password or secret has been embedded in the source. A password check performed only in browser JavaScript is not a secure boundary. Use a server-side access control mechanism before exposing the Admin page or public Firebase write access.

## Checks performed

- Admin page JavaScript syntax: passed with Node.js syntax check.
- Original controller JavaScript syntax: passed with Node.js syntax check.
- Android XML parsing: 16 XML files parsed successfully.
- Gradle compile: not completed. The wrapper attempted to download Gradle 9.5.0, but this environment could not resolve `services.gradle.org` (`UnknownHostException`).
- APK/device tests: not performed. Do not treat this source ZIP as a verified working APK.

## First device test sequence

1. Build debug APK with GitHub Actions or Android Studio and install over a backup copy of the existing app.
2. Confirm the original controller connects over the phone's local HTTPS/PIN URL and the live screen appears.
3. Test touch, swipe, Back, Home, Recents, volume and screenshot controls.
4. Test Feature 2 only on a non-sensitive app selected in Admin. SCRAPE remains disabled for financial/wallet package names.
5. Test Feature 4 ON/OFF and confirm injected remote gestures still work while physical touch is blocked.
6. Test Feature 1 URL override save/sync and confirm clearing the override restores the Kotlin default.

Keep the currently working APK until these tests pass.
