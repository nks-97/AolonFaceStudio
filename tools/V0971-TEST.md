# v0.9.7.1 — compact canvas editor

This UI-only update leaves NativeDial, AnalogDial, image encoders and BLE
transfer code unchanged. No original BIN is required.

- Designer is a full-height sibling of the other pages' ScrollView, not
  inside it. The preview uses the space left over after the header,
  selected-layer controls, tool shortcuts and fixed upload footer.
- Tap a live readout or decoration to select and drag it, or use the
  selected-layer dropdown (including hidden and locked layers).
- X/Y and Size update the preview immediately. Tap −/+ for one unit,
  or tap a numeric value to enter it directly. Existing element bounds
  and lock constraints apply. Amber readout values warn of possible
  circular clipping.
- Select an analog hand for shared pivot X/Y and independent length.
  Pivot edits respect the existing circular pivot limit and all hand
  locks. Use Clock for hand width, shape, color and clock mode.
- Select Dial marks for ring radius and size; choose style/color under
  Styles. Select Background for live photo pan/zoom (choose a photo first).
  Select a text/PNG decoration for X/Y and size. More opens properties.
- Background, Clock, Layers and Styles are separate detail screens with
  a fixed Done button. Only the detail list scrolls. Tapping a layer
  returns to the canvas. Undo, redo, Save and Upload are on the canvas.
- Hand asset ZIP export is now in Settings > Advanced diagnostics.
  The transfer footer is compact at rest; full status is available by
  tapping the status line. Scan results, progress and cancellation remain
  available during transfer. Session-only gallery and history are unchanged.

## Android smoke tests
1. Open Designer in portrait mode, verify no outer scroll and a visible
   watch preview, selector, X/Y/size, tool shortcuts, Upload and navigation.
2. Tap a visible readout, drag it, nudge X/Y, change size and enter an exact
   value. Verify preview and readout stay visible throughout.
3. Select a hidden or locked layer using the selector; verify show/hide,
   lock constraints and undo/redo. Test clipping warning and boundaries.
4. Test digital, analog and hybrid, including each hand pivot/length,
   marker radius/size, photo pan/zoom, and text/PNG position/size.
5. Open each detail page and return using Done; test selecting a layer
   from Layers. Verify settings and gallery remain reachable.
6. Tap Upload once; verify connection, progress, result and watch output.
   Verify device selection on first use and cancellation during setup.
7. Check compact layout on the actual phone at its font/display scale.
   Very short screens or landscape may have less usable preview space.

Host regression tests cover the existing pure Java geometry/compilers
and transfer simulation. Java syntax parsing is not an Android build;
actual layout, input handling and watch transfer require device testing.
