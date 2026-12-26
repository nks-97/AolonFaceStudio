# v0.9.2 — standalone digital compiler (experimental)
- No source BIN is needed to design, generate or quick-upload. The previous
  cached `original-22308001.bin` is deleted during startup; no vendor BIN
  or glyph asset is bundled. The remembered watch address is retained.
- Choose a photo or preset, edit elements and choose a clock font. Tap
  Upload to watch. A fresh install may require permissions, consent and
  watch selection once. Use Advanced > Export generated .bin if desired.
- Keep the known-working v0.9.1 APK/source and official Aolon app available
  for recovery. Test a simple digital design at default size first.
- `NativeDial` emits outer and inner headers, nine known dynamic entries,
  all six glyph strips (14 numeric/symbol frames; seven weekdays in each
  language variant), shared month/day resource, PA background, a separate
  background-only PA thumbnail, resource offsets, lengths and CRC.
- The known dial slot ID 22308001 and observed digital type/flag constants
  are intentionally retained for compatibility; they are not a source file.
  The built-in Classic clock uses Android sans-serif bold, not vendor glyphs.
- Existing adaptive background row encoder, tested 244-byte row limit and
  Bluetooth transfer/checks are retained. The previous template-specific
  generators remain in source for regression tests only. Advanced optional
  manual import of the two known samples remains separate from the compiler.
- The thumbnail is experimental: the original has a different PA mode
  (0x1e), whereas the generated thumbnail uses standard PA mode (0x00).
  Real firmware acceptance of fully synthesized resources, dynamic updates,
  font rasterization and the thumbnail is not yet verified. No analog
  clock, arbitrary dynamic types, or arbitrary entry ordering are added.
- On failure, stop rather than trying repeated uploads. Restore a known
  working dial using the previous APK or official app.

Host test (JDK 17, Bash, no original BIN and no Android SDK required):
```
javac -encoding UTF-8 -d test-out app/src/main/java/com/example/aolonfaces/{CustomDial,DialTransfer,DialLayout,ElementLayout,FontDial,NativeDial}.java tools/*.java
java -cp test-out com.example.aolonfaces.NativeDialSelfTest
```
The test uses synthetic glyph masks, checks generated PA frames, exact
simple background, offsets, shared resource, metadata, CRC, digest,
visibility, three scales, deterministic output and simulated transfer.
The previous CustomDial, DialLayout, ElementLayout and FontDial self-tests
can still be run with the development reference 22308001.bin; they are
not required to build or use the standalone compiler.
