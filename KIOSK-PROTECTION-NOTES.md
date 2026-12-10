# Kiosk Protection notes

This update adds an optional Lock Task Mode integration and an in-app emergency release control.

- Kiosk Protection is separate from Feature 4's physical touchscreen shield.
- It activates only if Android already reports this app as Device Owner. Ordinary Device Admin or Accessibility permission is not enough.
- No Device Owner provisioning instructions or provisioning flow are included, as requested.
- The app allowlists itself and the four selected AppPilot target packages before requesting Lock Task Mode.
- On Android 9+, `LOCK_TASK_FEATURE_GLOBAL_ACTIONS` is retained so the Android power/global-actions menu remains available.
- The settings screen has an explicit Emergency Release button. The existing Volume Up + Volume Down recovery shortcut for Feature 4 is unchanged.
- The physical Power key itself is not intercepted and does not directly trigger app code; Android reserves its handling. The power menu remains available, while the in-app emergency release is the app-controlled exit.
- Back behavior remains app-dependent. Lock Task Mode restricts leaving the locked task; it does not universally disable every Back action inside an app.

This source change has not been compiled with Android Gradle Plugin or tested on a physical phone in this environment. Verify Device Owner state, lock-task behavior, selected-app launches, power menu, emergency release, and remote-control gestures on the target device before relying on it.
