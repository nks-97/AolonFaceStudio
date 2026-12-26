# v0.8 — element designer (experimental)
- Keep the known working v0.7 APK and source backup.
- Load original `22308001.bin` and choose a background photo or preset.
- Select Hour, Minute, Date, Weekday, or Steps; drag its preview or use X/Y sliders.
- Select size (75–125%), color, or Hide. Reset one or all elements if needed.
- Date is the month/day pair; weekday has two original alternate strips edited together.
- Generate custom watch face after every change. Connect to GTR 3, run both queries,
  then install with the existing installer. Reconnect after each transfer.
- Test independent position changes first at 100% and original colors, then try
  resize/color/hide separately. Use the official app to restore if necessary.
- Existing background encoder and BLE uploader are unchanged. Default element
  settings produce byte-identical output to the v0.6.2 background generator.
- Only the verified 22308001 template is editable. The existing original-file
  allowlist and firmware/capability checks remain. No new dynamic types, custom
  fonts, battery element, arbitrary layer ordering or thumbnail edits are supported.
- Coordinates and resource meanings for date/weekday/steps are inferred; the
  approximate preview does not render the actual vendor glyphs. The circular
  boundary warning is approximate; overlaps can occur. Hide encodes transparent
  pixels without removing the dynamic entry. Short tokens remain unchanged in
  visible resized/recolored strips; their semantics are not fully known.
- Full Android compilation and real watch rendering of v0.8 are not verified.

Host tests (JDK 17; Bash, repository root):
```
javac -d test-out app/src/main/java/com/example/aolonfaces/{CustomDial,DialTransfer,DialLayout,ElementLayout}.java tools/{DialTransferSelfTest,CustomDialSelfTest,DialLayoutSelfTest,ElementLayoutSelfTest}.java
java -cp test-out com.example.aolonfaces.ElementLayoutSelfTest /path/to/22308001.bin
java -cp test-out com.example.aolonfaces.CustomDialSelfTest /path/to/22308001.bin
java -cp test-out com.example.aolonfaces.DialLayoutSelfTest /path/to/22308001.bin
```
