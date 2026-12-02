# NOIR / BLUSH Launcher

A Kotlin + Jetpack Compose Android home launcher with an editorial blush-pink and near-black visual language inspired by the supplied design reference.

## Current implementation

- Android HOME and DEFAULT intent filters so Android can offer it as a Home app
- Package visibility query for installed launchable activities
- Installed-app discovery and alphabetical sorting
- Searchable app drawer with a configurable 3–6 column icon grid
- Configurable app icon size and app-label visibility
- Live date/time display
- Persistent drawer preferences using Preferences DataStore
- Android RoleManager prompt to request the default Home role on Android 10+
- Custom adaptive launcher icon and branded system bars
- GitHub Actions debug APK workflow

## Build requirements

- Android Studio with Android Gradle Plugin 8.7.3 support
- JDK 17
- Android SDK Platform 35
- Android Build Tools 35.0.0

Open this repository in Android Studio and sync Gradle. The CI workflow uses Gradle 8.9.

## Build from a terminal

With Gradle 8.9 installed:

```bash
gradle assembleDebug
```

The debug APK is generated at:

`app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions

The workflow at `.github/workflows/android-build.yml` runs on pushes to `main` or `master`, and can also be started manually from the Actions tab. It installs the required Android SDK packages, builds the debug APK, and uploads `noir-blush-debug-apk` as a workflow artifact.

## Install and set as Home

1. Download the APK from a successful **Android CI** workflow run.
2. Install the APK on the Android device. You may need to allow installation from the app used to open the APK.
3. Press the device Home button and select **NOIR / BLUSH**, or open the app's Settings screen and select **Set as default launcher**.
4. To return to another launcher, change the default Home app in Android system settings.

## Design direction

- Blush pink: `#F4AFC0`
- Near-black: `#090909`
- Editorial typography, restrained icon details, generous spacing and a two-field layout

## Android limitations and development roadmap

Android restricts silently expanding the notification shade and locking the display for ordinary apps. These actions are not claimed as implemented. Native home-screen widget hosting, multi-page drag/drop layouts, wallpaper selection, icon-pack integration, advanced gesture configuration, backup/restore and release signing are not yet implemented. The current app is an early functional foundation, not a production-complete launcher.

## License

To be determined.
