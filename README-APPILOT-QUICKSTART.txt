vitRemote + AppPilot experimental update

1. Keep the whole repository structure. Do not upload only the app folder.
2. In Firebase Console, open Realtime Database > Rules and, for this temporary experiment only, copy the contents of firebase-database.rules.json. Those public test rules expire on 2027-01-07 UTC. Do not put real/private data in this database.
3. In admin/, copy admin-config.example.js to admin-config.js and set a new password privately. The actual password is not included in this ZIP and admin-config.js is ignored by Git.
4. Edit app/src/main/java/com/vvtool/vitremote/AppPilotWebActivity.kt: WEBSITE_URL and CLOSING_TEXT.
5. Edit AppPilotController.kt: SUPPORTED_AUTOMATION_PACKAGE to the exact package ID of the one app you want Feature 2 to automate.
6. Push the full repository to GitHub. Open Actions > Build vitRemote + AppPilot APK > Run workflow. Download artifact vitRemote-AppPilot-debug.
7. On the phone, install APK, enable the existing vitRemote Accessibility Service, keep original vitRemote PIN confirmation as before, and enable the existing Screen capture permission before using OCR automation.
8. Open admin/index.html from a browser with internet access (or host the admin/ folder as a static site). Enter the password you set in admin-config.js.

Feature 3 CLOSE means leave the selected app using Home when it is foreground. It does not force-stop another app; Android ordinary apps cannot do that.
This source was statically checked but could not be compiled in the authoring environment because services.gradle.org was unreachable. GitHub Actions must build it before installation; report any build error logs for correction.
