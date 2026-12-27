# v0.9.8.1 — independent icons and accessible colors
- Designer > Layers > + Icon opens seven built-in vector choices: battery,
  heart rate, calories, steps, seconds, charging, percent. Each is an
  independent decorative layer, not an extra firmware data descriptor.
- Up to eight built-in icons, in addition to six text/PNG decorations.
  Pick one, then drag or adjust X/Y/Size. Hide, lock, delete, reorder,
  undo/redo, and session snapshots use the existing decoration model.
- Select a numeric field or built-in icon and tap the palette icon next
  to the eye icon in the compact inspector. The Layers rows also have
  a direct palette action. Select a preset color or enter custom HEX.
  The existing More menu is retained.
- Live numeric color uses RGB565, as before. Built-in vector artwork is
  drawn into a transparent bitmap and tinted during the common background
  compositing path for both preview and generation. Imported PNG colors
  remain unchanged. An icon is static; the data field is live. The two
  have independent positions, visibility, size and color.
- No changes to compiler classes, upload flow, Finish or resizable sheets.
  No vendor BIN needed. Gallery remains session-only.

Device check: Add battery, set its color to blue, add battery icon and
set it to green, then move and hide each independently. Add a heart and
flame icon. Verify lock, undo/redo and session save/open. Upload a combined
design and check colors and visibility on the watch. Try custom HEX
#1234AB and black. Confirm no regressions to popup dragging and Finish.
The host test checks all previous compiler suites and adds 12 independent
numeric recolor cases. Android rendering and hardware remain unverified.
