# Personal Digital Vault

Offline-first Android document vault (Kotlin, Jetpack Compose, Material 3).

## Get the APK from GitHub
1. Create a new GitHub repository and upload everything in this folder, including the hidden `.github` folder.
2. Open the **Actions** tab, choose **Build APK**. It runs on every push, or click **Run workflow**.
3. When it finishes, open the run and download **PersonalDigitalVault-debug-apk** under *Artifacts*.
4. Unzip it and install `app-debug.apk` (allow "Install unknown apps").

No Gradle wrapper is needed: the workflow installs JDK 17 and Gradle 8.7.

## Icons
Launcher icons live in `app/src/main/res`:
- `mipmap-anydpi-v26/` adaptive icon (square + round) with themed monochrome layer
- `drawable/ic_launcher_foreground.xml`, `drawable/ic_launcher_monochrome.xml`, `values/ic_launcher_background.xml`
- `mipmap-mdpi … xxxhdpi/` PNG fallbacks (square + round)

`icon-pack/` holds the 1024 px master and the 512 px Play Store icon (not part of the build).

## Status
Phase 2: theme + accents, onboarding, profile with photo, family members with photos,
hero card and swipeable family cards on Home, floating Add sheet (placeholders).
