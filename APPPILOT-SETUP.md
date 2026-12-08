# AppPilot integration notes (temporary test build)

## Included
- Original vitRemote screens, LAN HTTP/WebSocket server, PIN, accessibility actions, MediaProjection video capture and original browser UI are retained.
- Feature 1: Accessibility foreground-package detection opens an in-app immersive WebView activity. Edit `AppPilotWebActivity.WEBSITE_URL` and `CLOSING_TEXT` in source before building. The close trigger is evaluated against text inside this WebView only. When it closes, it returns to the selected app and suppresses the immediate re-trigger.
- Feature 2: Firebase script commands `SCRAPE`, `FIND`, `TAP`, `SCROLL`, `WAIT`. For OCR, the user must first enable the existing vitRemote Screen capture/MediaProjection permission. ML Kit OCR is used from that consented screen capture; if unavailable, the device falls back to Accessibility-exposed text. `WAIT: TEXT=word` waits up to 60 seconds; `WAIT: 2s` waits for a duration. The source-controlled package allow-list is `AppPilotController.SUPPORTED_AUTOMATION_PACKAGE`; change it to the intended package and rebuild.
- Feature 3: Per-device OPEN and CLOSE/LEAVE APP. OPEN launches the selected app. CLOSE uses Android Home navigation only when that app is currently foreground. Ordinary Android apps cannot force-stop another app.
- Admin panel: `admin/index.html`. Copy `admin/admin-config.example.js` to `admin/admin-config.js`, set a new private password, and do not commit `admin-config.js`. Open the HTML in a browser with internet access.
- Android Firebase config is in `app/google-services.json` and matches `com.vvtool.vitremote`.

## Firebase database
The example `firebase-database.rules.json` allows temporary public read/write until 2027-01-07 UTC. This is intentionally temporary and is not secure for a permanent deployment. Apply it only to a test database with dummy data, then lock the rules again. A client-side website password does not protect the database from direct access.

## Important limitations
- No second pairing is added: the device registers automatically when the existing Accessibility Service starts and has internet access.
- Android 10 background activity launch policies can affect automatic Web Activity opening. Test on the target phone.
- Feature 2 uses an already user-approved MediaProjection session for OCR. If screen capture has not been enabled, it falls back to Accessibility-visible text and reports that fallback.
- Feature 2 is a sequential text-based automation prototype. It cannot interact with secure/protected screens, inaccessible canvas content, password fields or apps that hide accessibility content.
- This source has not been compiled or tested on a physical phone in this environment. GitHub Actions is included to compile it; run the workflow and test the original vitRemote features before daily use.
