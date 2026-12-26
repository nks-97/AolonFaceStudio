# v0.9.8 — Optional dynamic elements (experimental firmware semantics)

Based on v0.9.7.7; no editor layout, dialog resize, Finish screen, BLE
protocol or analog encoder changes. No original BIN at runtime.

## Development evidence
The existing user-supplied 466x466 references are used for inspection only.
Approximate PA background decoding exposes icons at the dynamic positions.
- 25516001 (WF 0A04) has a heart at 0x4204/0x020e, a flame at
  0x4004/0x020e, footprints at 0x4104/0x020e, and a lightning symbol
  at 0x4b04/0x000e. 25519001 and 25515001 corroborate heart/flame/steps.
- 25519001 has 0x4004/0x030e, 0x4104/0x020e, 0x4204/0x010e.
  25515001 has 0x4004/0x010e, 0x4104/0x010e, 0x4204/0x010e.
- D32429001 (WF 0C04) has 0x0704/0x010e next to hour/minute
  groups. Digital seconds in 0A04 is less certain.
- Original 22308001 background has a flame beside 0x4004. The native
  Steps field is corrected to 0x4104/0x020e; template-specific legacy
  regression classes retain their original descriptors.
- Distance, weather, sleep, AM/PM and other unverified fields deferred.
  Data mapping is inferred from icons/positions and type consistency,
  not a vendor specification or a hardware result.

## Test procedure
1. Open Designer > Layers > + Live element. New fields start hidden.
2. Choose Battery; adjust position/size using the existing inspector or
   drag directly; choose a color in More. The preview says 85, not measured
   watch battery. Actual value is determined by firmware. Use a custom
   text layer if a unit label is wanted.
3. Finish > Upload. Confirm battery number against the watch's own status.
4. Test heart rate and calories one at a time. Confirm that the existing
   Steps counter corresponds to actual steps, not calories.
5. Test Digital seconds separately; it is experimental, based on a 0C04
   reference. Check change over at least a minute. If wrong, hide it.
6. Test combined digital, analog and hybrid layouts. Hide or lock an extra
   element, undo/redo, save/open a session copy; check no loss of settings.
7. Restore v0.9.7.7 or a known-good dial if the watch rejects an upload.
   A successful transfer alone does not prove correct data semantics.
   No original BIN is required for generation.

The new fields share the current clock font. Each has independent visibility,
color, scale (75–125%), X/Y, and lock. Health values are illustrative in the
preview. Dynamic text width/placement and units may vary by firmware; numeric
battery has no baked-in percent sign. Gallery is still session-only.

## Host tests
Compile the non-Android Java classes and tools/*.java with JDK 17; run
ExtraDialSelfTest plus all twelve prior tests. The new test covers 48 mode /
visibility combinations, exact synthesized strips, positions, pointer
relocation, shared resources, CRC, metadata and PA corruption rejection,
and simulated transfer. MainActivity syntax was parsed using javac.
Android build, touch rendering, and real watch values remain unverified.
