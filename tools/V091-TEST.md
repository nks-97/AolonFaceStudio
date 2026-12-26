# v0.9.1 — Quick upload and simplified editor

Normal use: choose a background, edit elements, then tap **Upload to watch**.
First use requires accepting the warning, selecting the original verified
`22308001.bin` (if not already cached), granting Android Bluetooth permissions
and selecting your named GTR 3 from the scan results. The original file is
copied into private app storage and verified again on each restore. The device
address is saved only after the firmware and dial capability checks pass.
Later uploads reconnect to the remembered address and run all existing checks,
generate the design and start the existing transfer path automatically.
There is no automatic transfer on app launch. The upload tap is authorization
to replace the downloadable dial; the warning is shown on first use.

The firmware reply and characteristic-write acknowledgment must both arrive
before the dial query begins. The capability reply and its write acknowledgment
must both arrive before transfer. A mismatch, timeout, cancelled setup or design
change during setup stops the quick path. No automatic transfer retry is made.
Use Cancel / disconnect if needed; interrupting an active transfer may leave the
dial incomplete. Use the official app for recovery. Keep a working v0.9 APK.

Fonts and manual diagnostic tools are collapsible. Advanced / setup retains the
original inspector, manual BLE operations, original file selection, generation,
export and installation. Use Forget saved watch if the Bluetooth address changes.

Test on Android:
1. Start with no cached template or watch; tap Upload to watch, choose the verified
   file, grant permissions, select the watch. Check progress and actual display.
2. Edit an element; tap Upload to watch again. No file picker, scan selection or
   manual protocol buttons should be needed. Reopen the app and repeat.
3. Cancel the template picker, deny Bluetooth permission, cancel setup, turn
   Bluetooth off, and try with the watch disconnected. Confirm there is no write
   unless the compatibility checks and design validation pass.
4. Change design while connecting; confirm setup cancels and a fresh tap is needed.
5. Confirm manual mode still works. Test forgetting and reselecting the watch.

Existing CustomDial, ElementLayout, FontDial and DialTransfer are unchanged.
Generation is still synchronous; large images may briefly block the UI.
Saved template and device do not imply saved projects; the design itself is
not persisted. Reconnection depends on a stable BLE address and the official
app not occupying the connection. Full Android build and hardware test required.

Live analog hands are not implemented. The two supplied original files are
digital templates with no verified live hand records. Obtain a downloaded
analog dial BIN for this exact watch/firmware before adding moving hands.
