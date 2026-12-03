# NOIR / BLUSH Launcher

A minimalist Android HOME launcher built with Kotlin and Jetpack Compose. Its visual language follows the supplied reference: an editorial blush/black split, oversized date and time typography, restrained outlined icons and generous negative space.

## Current implementation

### Home screen
- Split editorial home surface with live date/time
- Persisted pinned shortcuts
- Multiple shortcut pages (four pinned apps per page), changed with horizontal swipes
- Optional home controls row for Widgets, App Drawer and Settings
- Multiple native Android widgets hosted in a vertically stacked home area
- Per-widget adjustable height, persistent ordering, remove controls and long-press drag reorder in widget management

### App drawer
- Queries installed activities that expose the Android launcher intent
- Alphabetical sorting and app-name search
- Configurable 3–6 column grid, 28–64 dp icon size and label visibility
- Tap to launch an app
- Long-press to pin/unpin an app on the home screen
- Hidden-app manager; hidden apps remain installed and can still be opened from an existing pinned shortcut
- Refreshes app discovery when the launcher resumes and prunes stale pinned/hidden package entries

### Appearance and settings
- System, light and dark modes
- Blush, lavender, mint and sky accent palettes
- Photo wallpaper selection with persisted URI and translucent home panels
- Default, serif, sans-serif and monospace clock typography
- Individually configurable dock shortcuts, drawer labels, grid columns and icon size
- Configurable swipe-up action (app drawer, widgets, settings or off)
- Home-page overview for switching between pinned-app pages
- Persisted settings using Preferences DataStore
- JSON export/import using Android's document picker, including appearance, layout, widget height, pinned apps and hidden apps
- Backup does not include the Android widget ID/binding because widget bindings are local to the Android app-widget host/device

### Android integration
- HOME and DEFAULT intent filters
- Package visibility declarations for launchable activities and widget providers
- Android 10+ default Home role request through RoleManager
- Native AppWidgetHost provider discovery, system-mediated bind consent, provider configuration and hosted AppWidgetHostView
- Adaptive app icon and theme-aware status/navigation bars

## Build requirements

- Android Studio compatible with Android Gradle Plugin 8.7.3
- JDK 17
- Android SDK Platform 35
- Android Build Tools 35.0.0
- Gradle 8.9

Open the repository in Android Studio and sync Gradle. There is no Gradle wrapper checked in yet; CI installs Gradle 8.9 directly.

## Build from a terminal

With Gradle 8.9 installed and Android SDK configured:

```bash
gradle --no-daemon assembleDebug
```

The debug APK is generated at:

`app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions

The workflow at `.github/workflows/android-build.yml` runs on pushes to `main` or `master`, and can also be started manually from the Actions tab. It installs the required Android SDK packages, builds the debug APK and uploads an artifact named `noir-blush-debug-apk`.

Every successful push to `main` also publishes or updates a rolling GitHub prerelease named **NOIR / BLUSH — Latest main build**, using the tag `nightly`. The release contains `app-debug.apk` directly, so it can be downloaded from the repository's **Releases** page without opening a workflow run. This is an unsigned development build; it is not a production-signed release.

- Latest APK release: [Releases](https://github.com/SacVarg/Launcher/releases)
- Per-run APK artifacts: [GitHub Actions](https://github.com/SacVarg/Launcher/actions)

### Optional release build

From **Actions → Android CI → Run workflow**, enable **Also build a release APK**. Without signing secrets, the release output is unsigned and suitable only for local testing.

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

## Design tokens

- Blush: `#F4AFC0`
- Near-black: `#090909`
- Alternate accents: lavender `#C7B5E5`, mint `#B9D8C4`, sky `#B9D7E8`
- Editorial typography, outlined vector dock icons, generous spacing and a two-field composition

## Known limitations and validation status

This is an actively developed launcher foundation, not yet a production-complete replacement for a mature launcher. The widget host supports multiple vertically stacked widgets with per-widget height and ordering. Freeform two-dimensional widget placement and interactive corner resize handles are not implemented.

Third-party icon-pack application and arbitrary two-dimensional shortcut placement remain future work. The current type-style control changes the clock typography; it does not load arbitrary user font files. The overview switches between existing pinned-app pages rather than providing a miniature live preview of every page.

Android restricts ordinary apps from silently expanding the notification shade or locking the display. Those actions are not claimed as implemented. The swipe-up action is configurable in settings. Swipe down closes the app drawer, horizontal swipes change pinned-shortcut pages, and long-press opens settings.

GitHub Actions has successfully compiled and packaged debug APK revisions. Physical-device interaction testing, widget-provider compatibility testing and a broader Android version/device matrix are still required before calling this production-ready.

## License

To be determined.
