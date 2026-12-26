# v0.9.3 — UI redesign (digital only)

Normal use: Designer > Background, Clock, Elements or Styles > Upload to watch.
No original BIN is needed. The remembered watch and first-use confirmation
preferences are preserved. All transfer and compiler core classes are unchanged.

- Bottom navigation: Gallery, Designer, Device, Settings.
- Designer: large drag-enabled preview, contextual panels, fixed upload footer.
  Background supports photos, the original presets and six solid colors.
  Tap an element in the preview to open its controls. Clock contains built-in
  and imported fonts; Styles contains horizontal, stacked and minimal layouts.
- Gallery: save, open, delete or create a new design. Up to six in-memory
  snapshots, including background, font, element settings and preview state.
  Save makes a copy; snapshots do not survive Activity recreation or process
  death. Persistent projects are a future milestone.
- Device: remembered watch status, scan, disconnect and forget watch.
  First-time scan selection appears in the shared footer, even outside Designer.
- Settings: optional manual diagnostics and file import/export. Not needed for
  normal uploads. Analog, battery and new dynamic types are not supported yet.

## Android smoke test
1. Upgrade from v0.9.2 and check the bottom navigation on your phone.
2. Switch tools and pages; edits should remain when you return to Designer.
3. Pick a photo, then choose a solid color, then a photo again.
4. Drag an element, change its color and size, and try an imported font.
5. Save a session copy, create a new design, then reopen the saved copy.
6. Tap Upload to watch once. Check progress, final status and live watch display.
7. On Device, forget the saved watch; tap Upload and select the GTR 3 from the
   footer. Verify the next upload reconnects without choosing the watch again.
8. Test cancel during connection setup (not while writing a dial). Check logs
   in Settings > Advanced diagnostics. Keep the v0.9.2 APK for recovery.

Host checks: Java 17 syntax parse of MainActivity; compile all pure Java core
and test classes; NativeDialSelfTest (no source BIN) and the five existing
image/layout/element/font/transfer tests passed. The Android APK and new UI
have not been compiled/rendered on an Android device in the host environment.
