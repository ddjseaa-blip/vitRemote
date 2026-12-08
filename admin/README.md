# AppPilot Admin (temporary test console)

1. Copy `admin-config.example.js` to `admin-config.js`.
2. Change `APPILOT_ADMIN_PASSWORD` to a new password you have not posted in chat.
3. Open `index.html` in a browser with internet access. Firebase compat SDK is loaded from Google's CDN.
4. Devices appear automatically after the vitRemote Accessibility Service initializes Firebase.

This is a temporary client-side password gate only. It is not server-side authentication. The Firebase Realtime Database rules must be restricted to a short test window and the test database must contain no private content. Do not use this setup for a public or permanent deployment.
