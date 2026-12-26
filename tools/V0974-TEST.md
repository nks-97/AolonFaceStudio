# v0.9.7.4 — focused editing workspace

- Designer and Gallery no longer display the transfer footer. The editor's
  weighted canvas gets the reclaimed height; its editing controls and popup
  tools are unchanged.
- The mint checkmark in the top toolbar opens a dedicated Finish screen.
  Opening it does not generate a BIN, connect, scan or start an upload.
  Finish uses a read-only preview of the current design: no selection guides,
  pivot ring or decoration handles. It displays enabled live elements even
  when the editor's optional sample-preview toggle is off. Some live data
  (e.g. steps/date/digital-only time) still uses sample values.
- Upload to watch is the only normal installation action, on Finish. Existing
  automatic generation, firmware/capability gates, remembered watch, first-use
  prompts and transfer protocol are retained. Progress, scan selection, status
  and cancel are displayed here. Tap status for details. Disconnect is offered
  when a connection remains after transfer. Return to Designer via back or
  Continue editing; navigation is blocked while upload setup/transfer is active.
- Gallery Upload opens that saved session copy in Finish (like Open, it replaces
  the current design). There is no write until Upload to watch is tapped.
  The session gallery is still not persistent.
- Device/Settings retain shared status, scan and cancellation controls for
  manual Bluetooth diagnostics; the normal upload button is absent there.
- Saving and successful spacing correction use brief toasts in the editor.
- No compiler, validation or BLE transfer core classes changed.

## Android smoke test
1. Launch and confirm Designer has no upload/footer/status section; compare
   available canvas height with v0.9.7.3.
2. Modify several elements. Open each of the four popup tools. Confirm changes
   and selected coordinates remain when closing them.
3. Tap the checkmark. Confirm no scan/write occurs yet. Preview should contain
   enabled elements but no selection boxes, center guides or pivot indicator.
   Try Continue editing and system Back; confirm the design and history remain.
4. Tap Finish, then Upload to watch. Test existing remembered-watch path and
   success, including Disconnect. Verify actual digital/analog/hybrid display.
5. Forget the watch in Device and retry via Finish. Check permission prompts,
   scan results, watch selection, cancellation, retry and progress visibility.
6. Try Back/Continue editing during setup or transfer. Navigation must remain
   on the transfer screen until completion or deliberate cancellation.
7. Save a session copy, go to Gallery, tap Upload for that copy, confirm
   correct preview and that no transfer starts until explicitly tapped.
8. Check Device/Settings manual scan, logs and existing diagnostic installer.
   Check layout on a short portrait screen, especially while scan results show.

## Host checks
Exact v0.9.7.3 MainActivity and Gradle blob hashes verified against GitHub.
Java syntax parse and drawable XML parsing passed. All 11 existing pure Java
self-tests passed (including simulated transfer); no Android SDK or Gradle
available locally. The Android UI, navigation, and physical Bluetooth behavior
are pending APK build/device tests.
