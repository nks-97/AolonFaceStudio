# v0.9.7.2 — rounded buttons and pop-up tools

UI-only follow-up to v0.9.7.1. The main canvas remains in place.
Background, Clock, Layers and Styles open in a bottom-aligned modal
dialog with a scrollable tool list and fixed Done control. The sheet
prefers the space below the preview, with a maximum height of 55% of
the usable display; on short screens it may cover part of the preview.
Dismiss using Done, Android Back or a tap outside the sheet.
Edits apply immediately, with no extra confirmation or commit.
The same tool views are reused to preserve editor selections.

- Rounded ripple buttons, vector icons with compact labels, highlighted
  navigation and selected tool, eye/eye-off visibility, upload icon.
- Undo/redo, Save, X/Y/size, direct drag, exact coordinate entry,
  one-click upload and the four main pages remain available.
- No changes to native compilers, device transfer or gallery storage.

## Android smoke test
1. Verify button corners, icon labels, selected navigation and
   accessibility labels at normal and larger font sizes.
2. Open each tool; confirm that the canvas stays behind the bottom
   sheet and that controls scroll inside the sheet only.
3. Change a color or marker style and observe the preview. Close
   using Done, Back and outside tap. Open the same tool repeatedly.
4. From Layers, select a layer; confirm the sheet closes and the
   quick inspector updates. Test More, nested dialogs and photo/font/
   logo pickers, including cancellation. Reopen the tools.
5. Tap the numeric X/Y/size values, nudge, drag and undo/redo.
6. Test digital, analog and hybrid one-click upload; verify progress.
7. Test rotating or resizing the Activity; gallery remains session-only.

Host: all ten existing pure Java regression suites passed, Java syntax
parse passed, icon XML well-formed, clean patch applicability verified.
Full Android build and actual rendering/interaction are not verified.
