# Personal Rotation Controller

A **non-root** Android app (Kotlin, Jetpack Compose, Material 3) that sets the screen rotation
per app. Target: Android 11 (API 30). Fully offline, no internet permission, no paid APIs.

> **Status:** the source was written carefully but was **not compiled or run on a device** by its
> author. The test table below is a checklist for you to fill in; it contains no real results yet.
> If the first GitHub build fails, copy the error from the Actions log and fix/ask for a patch.

## How it really works (and what it cannot do)

Android gives a normal app no way to change *another app's* orientation. What a non-root app can
do is change the **global** rotation settings, which this app does through:

| Mechanism | Used for |
|---|---|
| `Settings.System.ACCELEROMETER_ROTATION` | auto-rotate on (1) / locked (0) |
| `Settings.System.USER_ROTATION` | the locked rotation: 0 portrait, 1 landscape, 2 reverse portrait, 3 reverse landscape |
| `WRITE_SETTINGS` + `ACTION_MANAGE_WRITE_SETTINGS` | the special access needed to write them |
| `AccessibilityService` (window-state events only) | knowing which app just came to the front |

**Limitations you must know about**

1. If an app declares its own fixed orientation (many portrait-only apps, many games), Android
   ignores the global setting for that app. This app cannot override that without root.
2. After applying a rule, the service waits ~1 s and compares the real display rotation with the
   requested one. If they differ, the app shows "did NOT rotate ... probably locks its own
   orientation" (in the list and optionally as a toast). It cannot tell *why* the screen did not
   rotate; "app locked" is the most likely reason, and for Reverse portrait "your phone disables
   upside-down portrait" (very common) is the other.
3. **Auto rotate** and **System default** cannot be verified; the app only reports that it
   switched auto-rotate on.
4. Mapping assumes a phone whose natural orientation is portrait. Tablets may differ by 90 degrees.
5. The rotation changes after the app opens, so a short rotation animation is normal.
6. An overlay-window trick (a hidden window that requests an orientation) is sometimes used by
   other apps. It was deliberately **not** implemented because its behaviour on Android 11+ could
   not be verified here, and this project does not ship unverified claims.

## Behaviour and safety

- Work happens only when the foreground app **changes**. No polling, no timers except one 1-second
  check. Rotation is never re-written while you stay in the same app.
- Status bar, keyboard, dialogs and non-launchable system windows are ignored, so opening the
  keyboard does not flip the rotation.
- Before the first change your own values are saved (baseline). They are restored when you open an
  app without an active rule, switch the master switch off, disable the service, press "Restore",
  or restart the phone (BootReceiver).
- If you change rotation yourself (quick settings tile) while a rule is active, the app notices
  the values are no longer the ones it wrote and **does not overwrite your choice**.
- If the app process is killed, the saved state still allows restoring at the next app switch or
  at boot.
- Permission denied: rules show "permission missing" and a one-time toast; nothing is changed.

## Permissions

| Permission | Why |
|---|---|
| Accessibility service (you enable it manually) | detect the foreground app; reads no screen content |
| Modify system settings (you allow it manually) | change rotation settings |
| RECEIVE_BOOT_COMPLETED | restore your rotation after a restart |
| Notifications | **not used**; the app shows no notifications, so POST_NOTIFICATIONS is not requested |

No root, no ADB, no QUERY_ALL_PACKAGES (a `<queries>` entry makes launchable apps visible), no internet.

## Build the APK with GitHub (no Android Studio)

1. Create a new GitHub repository.
2. Upload **everything** in this folder (keep the folder structure). The hidden `.github` folder
   must be uploaded too. If your browser skips it: *Add file > Create new file*, type
   `.github/workflows/build.yml` as the name and paste the contents of `build.yml`.
3. Open the **Actions** tab. The workflow "Build Debug APK" runs on every push (or press
   *Run workflow*).
4. When it is green, open the run and download the artifact **PersonalRotationController-debug-apk**
   (a zip containing `app-debug.apk`). Install it on the phone.

The workflow uses Gradle 8.7 directly, so no Gradle wrapper files are required.
`targetSdk` is 30 as requested; that is fine for a personal APK (the Play Store would not accept it).

## First-time setup on the phone

1. Open the app, press **Enable** next to *Accessibility service*, find *Personal Rotation
   Controller*, turn it on. (Android 13+: see Troubleshooting if it is greyed out.)
2. Press **Allow** next to *Modify system settings* and switch it on.
3. Turn on **Apply my rotation rules**.
4. Pick an orientation for an app, make sure "Rule on" is on, then open that app.

## Test plan (fill in your own results)

Pre-conditions: both permissions granted, master switch on, auto-rotate normally ON in system settings.
"Expectation" is a prediction from how Android works, not a measured result.

| # | Test | Expectation | Result |
|---|---|---|---|
| 1 | Facebook Lite -> Landscape | Uncertain; if the app locks orientation the status says "did NOT rotate" | |
| 2 | YouTube -> Portrait | Normal browsing should stay portrait; fullscreen video uses its own logic | |
| 3 | Chrome -> Landscape | Chrome follows the system setting, so it should rotate | |
| 4 | WhatsApp -> Portrait | Should stay portrait | |
| 5 | Switch Chrome (Landscape) -> WhatsApp (Portrait) -> Home | Each switch applies that rule; Home restores your original auto-rotate | |
| 6 | App that locks its orientation | Screen does not rotate; app shows the limitation message | |
| 7 | Revoke "Modify system settings", open a ruled app | Nothing changes; "permission missing" status and toast | |
| 8 | Turn accessibility service off while a rule is active | Original rotation settings are restored | |
| 9 | Force-stop the app / kill the service, then reopen any app | Service restarts; original settings restored on next switch | |
| 10 | Restart the phone while a rule was active | After boot, original rotation settings are back | |
| 11 | Toggle auto-rotate by hand in quick settings while in a ruled app | Your choice is kept (not overwritten) | |
| 12 | Open the keyboard / a dialog inside a ruled app | Rotation does not flip back | |

## Troubleshooting

- **Accessibility switch greyed out / "Restricted setting"** (Android 13+, sideloaded APK):
  Settings > Apps > Personal Rotation Controller > three dots > *Allow restricted settings*.
- **Stops working after some time:** set battery to *Unrestricted* and allow auto-start
  (Xiaomi, Oppo, Vivo, Samsung and others kill background services aggressively).
- **Screen does not rotate in one app:** most likely that app locks its orientation.
- **Reverse portrait does nothing:** your phone probably disables upside-down portrait.

## Project layout

```
.github/workflows/build.yml          GitHub Actions build
app/src/main/AndroidManifest.xml
app/src/main/java/com/personal/rotationcontroller/
  RotationEngine.kt                  global rotation writes + baseline/restore logic
  RotationAccessibilityService.kt    foreground detection + verification
  BootReceiver.kt                    restore after restart/update
  Prefs.kt, Models.kt                local storage and data classes
  AppRepository.kt                   launchable apps + icon cache
  MainViewModel.kt, MainActivity.kt, Ui.kt, Permissions.kt
```
