
## Open and build (Android Studio)
File > Open > select this folder, let Gradle sync, press Run.
Debug APK from the command line: `./gradlew assembleDebug` (needs JDK 17 and the Android SDK; Android Studio sets both up). Output: `app/build/outputs/apk/debug/`. Release signing: create your own keystore, never commit it.
