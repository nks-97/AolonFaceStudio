# v0.9.7.3 — minimalist controls and digital preview alignment

- Top actions, four editor tools, visibility, More and popup Close are
  real centered vector icons without text or permanent button fills.
  Long press (API 26+) and accessibility descriptions retain their labels.
  Bottom navigation keeps labels; upload remains a prominent labeled action.
- No persistent inspector/canvas box styling. Popup behavior and fixed
  non-scrolling canvas are preserved.
- Styles > Clean dial removes all internally drawn marks/rings. It does
  not remove marks embedded in a photograph. Layer locking is respected.
- Digital hour/minute preview now draws the actual two adjacent fixed-size
  frames from renderNativeFrames, with the same Typeface, cell dimensions,
  quantized alpha and RGB565 color as NativeDial. The group is centered on
  its stored coordinates. No wire-format anchor changes are made without
  a measured firmware reference.
- Hybrid preview displays a 12-hour hour group (based on the supplied
  watch photo); the digital-only sample remains 10:08. Native time format
  is controlled by firmware. Other dynamic readouts are still approximate.
- When both digital groups are visible and too close on the same row, the
  subtitle shows a spacing warning. Tap the subtitle, or choose More >
  Fix digital clock spacing (also in Styles). This preserves order, Y,
  sizes and colors, with at least 8px between frame rectangles. It respects
  locks and refuses an impossible fit; there is no silent repositioning
  at upload time. Adjust inward or shrink if the repair cannot fit.

## Device test
1. Check icon-only top/editor toolbar, compact controls and all four popups.
2. Create a hybrid layout, place minute to the left of hour on the right
   half of the dial, with a small gap. Check the corrected glyph preview.
3. Tap Fix spacing if warned; upload once. Compare on-watch position and
   gap at a similar time. If mismatch remains, export generated BIN and
   provide preview plus watch photo (preferably same time).
4. Try mixed font/size, hidden digits, a stacked layout and clean dial.
5. Confirm both analog and digital upload still work.

## Host checks
Pure Java regression suites: all ten prior self-tests and the new
ClockSpacingSelfTest passed; Java syntax parse passed. Android SDK/Gradle
and a GTR 3 are not available in the host. Device glyph group anchoring
and Android drawing are not proven by these host tests.
