# v0.9.7 — Layer-based designer

- Designer > Layers replaces Elements. The list exposes individual live-element
  visibility and lock controls; unavailable elements are marked [Mode].
  Choose Hybrid to combine analog and digital readouts. Clock mode can still
  hide an otherwise locked element.
- Add up to six static decorations, custom text (1–60 characters) or a
  transparent PNG logo. Edit X/Y center, font size or logo longest side, and
  text HEX color. Drag on the preview, use Show/Hide, Lock/Unlock, Up/Down,
  or Delete. Static items are composited onto the same background for preview
  and BIN generation. They do not become new firmware dynamic types.
- The background and dial-mark order, and the order of native live elements,
  remain unchanged. Up/Down only reorders unlocked decorations among one
  another. The list groups live layers; it is not a firmware z-order editor.
- Lock protects layer edits and visibility. The analog hands share a rotation
  center, so locking any hand also prevents pivot changes. The live hour and
  minute share a font, so locking either prevents font changes.
- Background > Photo zoom / position offers 100–300% zoom and bounded pan
  percentages. A new photo/preset resets crop. The decoder samples new photos
  to roughly 1024px maximum to bound memory.
- Custom HEX colors are available for the background, digital readouts,
  hands, dial marks and text. Actual device output is quantized by the
  existing RGB565 encoder. Very detailed graphics can be approximated by
  the existing row compression.
- Undo/Redo retains up to ten edits in each direction within the session;
  continuous preview drags and sliders are grouped as one edit. Session
  Gallery copies include decorations, locks and crop. Neither Gallery nor
  history persists across process death. No source BIN is required.

## Android smoke test (not run on host)
1. Open Designer > Layers; enable/disable individual elements in Hybrid.
2. Add text, import a transparent PNG, reposition both and try changing their
   order while overlapping. Hide, show, lock and unlock each; verify that
   locked layers cannot move, edit or reorder.
3. Pick a photo, change zoom/pan, and try custom HEX colors on each element.
4. Drag a layer, Undo once and Redo once. Try undoing a visibility change,
   background change, and layer deletion. Save a session design, make a new
   one and reopen the original.
5. Upload Digital, Analog and Hybrid; inspect decorations, live time and
   element visibility. Try a blank design. Keep v0.9.6 APK for recovery.
6. Confirm one-click upload and Settings diagnostics remain functional.

## Host tests
Compile all non-Android Java core classes and `tools/*SelfTest.java` with
JDK 17. LayerGeometrySelfTest covers 432 crop configurations, aspect ratio,
HEX validation and ordering. NativeDialSelfTest, AnalogDesignSelfTest,
AnalogDialSelfTest, VisibilitySelfTest and all five previous reference-BIN
regression tests passed. MainActivity was parsed with javac; Android-specific
type checking, layout rendering, layer compositing and hardware testing were
not run. The compiler and BLE transfer classes are unchanged.
