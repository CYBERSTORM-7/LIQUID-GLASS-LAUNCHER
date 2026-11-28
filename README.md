# Liquid Glass Launcher — Galaxy S21+ project

An Android launcher prototype built with Kotlin + Jetpack Compose. Targeted for modern Samsung phones, including the Galaxy S21+ running Android 15 / One UI.

## Implemented in this build
- HOME/default-launcher entry point (choose it in Settings > Apps > Default apps > Home app)
- Reads installed launchable apps and launches them
- App drawer with filtering/search
- Search overlay
- Clock and date
- **Gridless/free-placement home icons**: enter Arrange mode using the gear at the top-right; drag icons anywhere within the home icon area. Their normalized positions save automatically.
- Reset free icon positions
- Glass-styled dock, search field, app drawer and settings panel
- Glass opacity and blur-intensity sliders save across restarts
- Dark-glass toggle
- Wallpaper chooser shortcut
- Swipe up to open drawer; Android back closes overlays
- GitHub Actions workflow for cloud APK compilation

## Build an APK
### Android Studio
1. Install Android Studio (current stable) and its Android SDK.
2. Extract the project ZIP and open `LiquidGlassLauncher`.
3. Allow Gradle sync to finish.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Install the debug APK on your S21+.

### Cloud build (no Android Studio locally)
1. Create a GitHub repository and upload the contents of this project.
2. Push to the `main` branch, or open Actions and manually run **Build Liquid Glass Launcher APK**.
3. Download the `LiquidGlassLauncher-debug-apk` artifact from the successful workflow run.

## Notes / current limitations
This is a working project foundation, not a finished commercial launcher. The free-position layout is drag-adjustable but not yet a full icon/folder editor. It does not yet host Android's native AppWidgetHost widgets, implement true background blur/refraction (the glass is layered translucent material), icon packs, backup/restore, or a complete gesture mapping engine. The project has not been compiled or tested on a physical S21+ in this environment; use the cloud/Android Studio build to catch any build issues.
