# Virtual DJ By Taygan — V2 Android project

## Build an installable APK with GitHub Actions
1. Sign in to GitHub and create a new repository.
2. Upload the contents of this project folder to the repository (keep the `.github/workflows/build-apk.yml` file).
3. Open the repository's **Actions** tab.
4. Select **Build Virtual DJ By Taygan APK** and choose **Run workflow** (or push to `main`).
5. Open the completed workflow run and download the artifact named `Virtual-DJ-By-Taygan-debug-apk`.
6. Extract the downloaded artifact. It contains `app-debug.apk`.
7. Transfer `app-debug.apk` to your Android phone and open it to install. Android may ask you to allow installation from that file app.

## Build locally with Android Studio
1. Open this folder in Android Studio.
2. Allow Gradle sync to complete.
3. Select Build > Build Bundle(s) / APK(s) > Build APK(s).
4. The debug APK is normally written to `app/build/outputs/apk/debug/app-debug.apk`.

## Project details
- Application ID: `com.taygan.virtualdj`
- Minimum Android: 6.0 (API 23)
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin plugin: 2.0.21

This is a debug APK build workflow for personal testing. A signed release APK for distribution requires a release signing key and secure signing configuration.
