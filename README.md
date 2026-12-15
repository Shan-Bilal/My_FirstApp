# Pocket PDF Reader

A small offline Android portfolio variant of the legacy viewer in this repository. Open a PDF from Android's document picker or use the bundled two-page synthetic example. Navigate one page at a time with the Previous and Next buttons. The app does not request internet access, show ads, or use a media account.

## Changes and scope

The portfolio build replaces the legacy PDF library and advertising dependencies with Android's built-in PdfRenderer and standard document picker. It intentionally packages only the new source set in app/src/portfolio. The original source, assets and commit history can remain unchanged. The ten older bundled PDFs are not included in this variant or the review package, and were not opened during preparation. Check rights before redistributing any of those historical assets.

The selected provider's file is streamed to a private cache, capped at 50 MB, so PDF rendering works even with providers that don't return a seekable stream. The temporary file is cleaned up when another PDF is opened or the reader closes. Broken, inaccessible and password-protected PDFs show a short message. The viewer is intentionally a small demo, not a document editor; it does not persist page position after closing or offer text search.

## Build and run

Open the project in Android Studio with JDK 17 and Android SDK 35. Run `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug` on macOS and Linux, or run the app module in Android Studio. The updated wrapper pins Gradle 8.9. The portfolio application ID is separate from the original. Android 8.0 or later is required.

## Verification

The source passed Gradle `:app:assembleDebug` with JDK 17 and Android SDK 35. The offline test environment used the installed SDK AAPT2 to link resources. The debug APK signature, launcher and exact presence of the bundled two-page synthetic fixture were checked. No Android emulator or phone was used, so runtime rendering has not yet been verified.

Manual smoke test: install the debug APK on a test device, open the sample, verify Page 1 of 2 and its heading, tap Next, verify Page 2 of 2 and that Next is disabled, then return to Page 1. Open a local sample via the picker, cancel a picker, and try a corrupted or password-protected sample without real personal data.
