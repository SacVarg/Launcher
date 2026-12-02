# NOIR / BLUSH Launcher

A Kotlin + Jetpack Compose Android home launcher with an editorial blush-pink and near-black visual language based on the supplied reference.

## Current implementation

- Android HOME and DEFAULT intent filters so Android can offer it as a Home app
- Package visibility query for installed launchable activities
- Installed-app discovery, alphabetical sorting and instant name search
- App drawer with a configurable 3–6 column icon grid
- Configurable app icon size and app-label visibility
- Long-press an app in the drawer to pin or unpin it on the home screen
- Swipe horizontally through pages of pinned shortcuts (four shortcuts per page)
- Swipe up to open the app drawer; swipe down to close it
- Long-press the home surface to open settings
- Live date/time display
- System, light and dark appearance modes with a persistent selection
- Persistent preferences and pinned apps using Preferences DataStore
- Native Android widget provider discovery, bind-consent and configuration flow
- Hosts the selected Android widget view on the home screen and provides a remove/manage screen
- Android RoleManager prompt to request the default Home role on Android 10+
- Custom adaptive launcher icon and branded system bars
- GitHub Actions debug APK workflow
- Optional release APK build, with signing credentials read from GitHub Secrets

## Build requirements

- Android Studio with Android Gradle Plugin 8.7.3 support
- JDK 17
- Android SDK Platform 35
- Android Build Tools 35.0.0

Open this repository in Android Studio and sync Gradle. CI uses Gradle 8.9.

## Build from a terminal

With Gradle 8.9 installed:

```bash
gradle assembleDebug
```

The debug APK is generated at:

`app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions

The workflow at `.github/workflows/android-build.yml` runs on pushes to `main` or `master`, and can also be started manually from the Actions tab. It installs the required Android SDK packages, builds the debug APK, and uploads `noir-blush-debug-apk` as a workflow artifact.

### Optional release build

From **Actions → Android CI → Run workflow**, enable **Also build a release APK**. Without signing secrets, the release output is unsigned and is suitable only for local testing.

To sign releases, add these repository secrets:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded JKS/keystore file
- `ANDROID_KEYSTORE_PASSWORD`: keystore password
- `ANDROID_KEY_ALIAS`: key alias
- `ANDROID_KEY_PASSWORD`: key password

The workflow passes these values only through the job environment. No signing key or password belongs in the repository. The release artifact is uploaded as `noir-blush-release-apk`.

## Install and set as Home

1. Open a successful **Android CI** workflow run and download the `noir-blush-debug-apk` artifact.
2. Extract the ZIP file to obtain `app-debug.apk`.
3. Install the APK on the Android device. You may need to allow installation from the app used to open the APK.
4. Press the device Home button and select **NOIR / BLUSH**, or open the app's Settings screen and select **Set as default launcher**.
5. To return to another launcher, change the default Home app in Android system settings.

## Design direction

- Blush pink: `#F4AFC0`
- Near-black: `#090909`
- Editorial typography, restrained icon details, generous spacing and a two-field layout

## Known limitations and roadmap

This is an early functional launcher foundation, not a production-complete replacement for a mature launcher. The current widget host supports one selected widget at a time; widget placement is in the home layout's widget area, but drag/drop positioning and user-controlled resize handles are not implemented. Other planned work includes wallpaper selection, icon-pack integration, hidden-app management, backup/restore, custom font selection, a larger shortcut dock and configurable gesture mapping.

Android restricts ordinary apps from silently expanding the notification shade or locking the display. Those actions are not claimed as implemented. Notification shade opening and secure screen locking require system-supported user actions, privileged access, or device-specific capabilities.

Runtime validation on physical devices and a broader Android version/device matrix is still required before calling this production-ready.

## License

To be determined.
