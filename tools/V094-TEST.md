# v0.9.4 — Analog editor preview and hand assets (not an analog watch compiler)

## User workflow
- Designer > Clock > Digital / Analog / Hybrid.
- Analog and Hybrid show live hands from the phone clock. Choose a hand
  and customize its length, width, color and shape. Move the common pivot.
  Turn seconds on/off. Choose tick, Arabic or Roman markers.
- The analog and hybrid upload button is intentionally disabled.
  No static hands are baked into a BIN or sent as a substitute for live hands.
- In Digital mode, optionally enable "Include markers in digital uploads".
  This adds static dial markers to the existing background encoder; the
  watch's digital clock/date/steps remain dynamic. Default Digital mode
  with the checkbox off retains the v0.9.3 behavior.
- Analog controls are included in the existing session Gallery snapshots.
- Export hand assets (ZIP) creates hour.png, minute.png, second.png and
  pivots.json, from scratch. These are development assets, not installable
  watch files. No vendor BIN or vendor asset is required.
- Other features and native digital compiler and BLE uploader are unchanged.

## Technical blocker
The GTR 3 samples use WF 0A04, a 20-byte record table beginning at file
offset 76, with PA images. Both samples lack a verified live hand record.
The related open-source GloryDial Studio/ClockFaceEdit format uses
24-byte block descriptors and a different type map and image layout.
The MK66 editor's hand metadata report is also for a different format.
We must not transpose those hand record IDs or pivot fields into WF 0A04
without evidence. References:
- https://github.com/coolsteel712/GloryDial-Studio/blob/main/glorydial/formats/descriptor.py
- https://github.com/janaboy74/wfeditormk66/issues/5
A confirmed GTR 3 analog market BIN is a development-only reference that
would allow analysis of hand entry type, geometry, resource encoding and
pivot placement. It would not be bundled or required at runtime.

## Tests
JDK 17 host tests (Bash):
```
javac -encoding UTF-8 -d test-out app/src/main/java/com/example/aolonfaces/{AnalogDesign,CustomDial,DialTransfer,DialLayout,ElementLayout,FontDial,NativeDial}.java tools/*.java
java -cp test-out com.example.aolonfaces.AnalogDesignSelfTest
java -cp test-out com.example.aolonfaces.NativeDialSelfTest
```
Device smoke test: verify live hand preview changes every second; edit
individual hands and pivot; save and restore from session Gallery; export
ZIP and inspect PNG transparency; switch back to Digital, enable markers,
upload once and confirm that time updates on watch. Switch markers off
and upload the original digital design. Check that Analog/Hybrid cannot
generate or transfer a watch BIN from the normal or Advanced UI.
No Android SDK or physical device is available to host tests.
