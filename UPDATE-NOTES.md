# vitRemote + AppPilot update notes

This source update separates the local vitRemote controller UI from the Firebase AppPilot admin UI and adds a package-to-website map for Feature 1.

## Feature 1 website mapping
Edit `app/src/main/java/com/vvtool/vitremote/AppPilotWebsiteConfig.kt`:

```kotlin
val websites = mapOf(
    "exact.android.package" to "https://your-site.example"
)
```

The package key must exactly match the selected Android package. Unmapped packages load `DEFAULT_WEBSITE`.

## Admin separation
- `app/src/main/assets/index.html`: original local vitRemote controller only.
- `admin/index.html`: Firebase AppPilot admin.

## Feature 2
The existing Firebase command listener supports OPEN, CLOSE, FIND, TAP, SCROLL, WAIT and SCRAPE. Results are written to `apppilot/results/{deviceId}/{commandId}`. The phone requires internet access to Firebase; it does not need the local HTTP controller connection. SCRAPE is blocked for package identifiers that look like financial or wallet apps; use a non-sensitive test app for cloud text results.

## Feature 4
The Accessibility overlay remains best-effort and device-dependent. The app reports effective overlay status to `apppilot/devices/{deviceId}/feature4Status`. Volume Up + Volume Down is the local recovery shortcut. Ordinary Accessibility services cannot reliably block the physical power button or all gesture-navigation system actions.

## MediaProjection
The main screen now watches for Accessibility becoming enabled and then opens the Android-owned screen-capture consent activity. The user must approve the system prompt. Android may require a fresh consent after process/session changes.

## Build and testing
The source ZIP was checked for archive integrity. A local Gradle build could not be run in this environment because the Gradle distribution host was unreachable (DNS/network unavailable). Run the included GitHub Actions workflow and test each feature on the actual phone before relying on it. No claim of verified APK build or perfect device behavior is made.

## Firebase security warning
The project currently uses Realtime Database without Firebase Authentication. Do not use public read/write rules for real devices or sensitive data. Restrict database rules and add device authentication before production use.
