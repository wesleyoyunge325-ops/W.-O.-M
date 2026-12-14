# Aviator Research Lab — Android prototype 0.1

This is a **starter source project**, not an installed APK and not a validated production recorder.

## What this prototype does
- Requests Android screen-capture consent (MediaProjection).
- Runs a foreground service while capture is active.
- Crops an approximate upper-screen band based on the supplied HONOR X6c screenshots.
- Uses on-device Google ML Kit Latin text recognition.
- Saves OCR snapshots and observation times to a CSV in the app's external-files directory.

## Important limitations
- It saves OCR snapshots, **not a guaranteed one-row-per-round dataset**.
- It does not yet robustly align overlapping history sequences or distinguish repeated multipliers by round identity.
- It polls about every 1.3 seconds; fast successive rounds can be missed.
- Crop coordinates are approximate and must be calibrated on the actual phone.
- OCR may misread values. All rows are marked REVIEW_REQUIRED.
- Android may stop capture when the user revokes permission, the service is stopped, or the system interrupts it.
- It does not click Bet buttons or place wagers.

## Build
Open this folder in Android Studio (or a compatible Android IDE), allow Gradle sync, then build the debug APK. The project uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compile/target SDK 35, and ML Kit text recognition.

For a phone-only workflow, use a reputable Android IDE that supports Gradle projects. Do not install APKs from unknown third-party sites. Review permissions before granting screen capture.

## Test procedure
1. Install your own debug build.
2. Open this app and tap Start screen monitoring.
3. Approve Android's screen-capture prompt.
4. Switch to Betika and open Round History.
5. Keep the history visible for several minutes.
6. Stop monitoring in this app and export the CSV.
7. Check the snapshots manually against the displayed history.

No prediction of future multipliers is performed.
