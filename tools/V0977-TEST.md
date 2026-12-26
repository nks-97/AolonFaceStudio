# v0.9.7.7 — original full-width popup, draggable existing grip

Base: v0.9.7.4. No visual changes to the sheet, initial height, original
32 x 4 dp bar, width, gravity, dim amount, header, padding or contents.
The dialog intercepts gestures starting in an invisible centered grip
hit area. Hold the gray bar and drag upward to expand continuously,
or downward to the original height. Tap has no effect. The maximum
is 95% of the visible screen; reopening restores the original height.
Content scrolling remains separate. Upload and compiler code unchanged.

Device test: open Clock, compare with v0.9.7.4, drag the original gray bar
up by about 150 px and down again without lifting midway. Confirm bottom
edge and full width stay fixed. Repeat on Background, Layers and Styles.
Tap the grip, scroll content, close using X and reopen. Check the Finish
screen. Host geometry tests do not establish Android touch behavior.
