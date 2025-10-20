## LocalLink

An Android application built with Java and Gradle that connects people to nearby resources and services. The project is structured as a standard Android app module (`app/`) and is ready to build with Android Studio or the Gradle command line. Firebase is integrated via `google-services.json` for services like Analytics, Cloud Messaging, or Realtime Database/Firestore (depending on your configuration).

### Key Features
- Authentication with Firebase Auth (email/password login and registration)
- User profiles stored in Firestore (display name and Base64 avatar); edit profile
- Unified home feed (posts and issues) with RecyclerView, like, share, and detail views
- Posts: create, edit, delete, attach image from gallery, view details, share
- Events: upcoming/previous lists, create/edit with draggable map pin, details, share
- Issues: report issues with location selection on map; detail view with map
- Interactive Map screen with markers for issues/events; tap to open detail
- Open in Google Maps/intent deep links for navigation to event/issue locations
- Real-time updates backed by Firebase Firestore snapshot listeners
- Settings: profile editing and sign out
- Built with AndroidX, Material components, and Gradle build variants
- Firebase-ready via `app/google-services.json`

### Requirements
- Android Studio (Hedgehog/Koala or newer) with Android SDK and build tools
- Java 17 (or your Android Studio’s bundled JDK)
- Android device or emulator (API level aligned with the project’s `build.gradle`)

### Getting Started
1. Clone or copy this project to your machine.
2. Open the project in Android Studio:
   - File → Open → select the project folder.
   - Let Gradle sync complete.
3. Connect a device or start an emulator.
4. Run the app:
   - Press the Run button in Android Studio, or
   - Use Gradle from the terminal:

```bash
./gradlew assembleDebug
```

The generated APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

### Firebase Setup
This project already includes `app/google-services.json`.

If you need to reconfigure Firebase:
1. Create a project in the Firebase console.
2. Add an Android app with your package name (check `app/src/main/AndroidManifest.xml`).
3. Download the new `google-services.json` and place it at `app/google-services.json`.
4. Ensure the Google Services Gradle plugin is applied in your Gradle files as per the Firebase setup guide.

### Project Structure
- `app/src/main/java/…` – Java source code
- `app/src/main/res/…` – Android resources (layouts, drawables, menus, values)
- `app/src/main/AndroidManifest.xml` – App manifest
- `app/build.gradle` – App module Gradle configuration
- `build.gradle` (root) – Project-level Gradle configuration
- `gradle/wrapper/*` – Gradle wrapper files
- `google-services.json` – Firebase configuration

### Building Variants
- Debug build:
  - Android Studio Build Variant: `debug`
  - Terminal: `./gradlew assembleDebug`
- Release build (requires signing config):
  - Configure a signing config in `app/build.gradle` or via Android Studio.
  - Terminal: `./gradlew assembleRelease`

### Code Style
- Java, AndroidX, and Material components
- XML-based layouts under `app/src/main/res/layout`
- Keep variable and method names descriptive and readable

### Testing
- Android Instrumented Tests: `app/src/androidTest/java`
- Unit Tests: `app/src/test/java`
- Run from Android Studio or via terminal:

```bash
./gradlew testDebug
./gradlew connectedDebugAndroidTest
```

### Troubleshooting
- Gradle sync issues: Use the bundled JDK from Android Studio and ensure network access for dependency downloads.
- Firebase errors: Confirm `google-services.json` is present under `app/` and that package names match.
- Resource merge errors: Check for duplicate resource names across `res/` folders.

### Contributing
Pull requests are welcome. For major changes, open an issue first to discuss what you’d like to change. Please follow standard Android code style and keep changes focused.

### License
Specify your license here (e.g., MIT). If none, remove this section or add your chosen license later.


