# Aolon Face Studio 0.2 — diagnostic prototype

This source project is not a compiled APK. The app has a photo background editor,
read-only BLE service discovery and a local watch face binary inspector.
It never sends watch face or firmware commands. The inspector checks a sample-derived
24-byte little-endian header, length, CRC32, WF signature and 466 x 466 dimensions.
Structural checks do not establish compatibility or installation safety.

## GitHub Actions
Create a private repository, extract this archive and commit all files and directories
(including the hidden .github directory) into the repository root on main.
Open Actions > Build Android test APK > Run workflow if the push did not start it.
Download AolonFaceStudio-debug from the successful run's Artifacts section.
Extract app-debug.apk and install it on your own Android phone.
This configuration has not been executed or hardware tested.

## Local build
JDK 17, Android SDK 35 and Gradle 8.9 are required.
Run gradle :app:assembleDebug from the repository root.

Do not upload the original Aolon app or personal data to the repository.
"# AolonFaceStudio" 
