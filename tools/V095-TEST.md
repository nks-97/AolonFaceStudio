# v0.9.5 — experimental native analog compiler

Source evidence: user-provided `sample watchfaces.zip` contained 9 BIN
files, 7 unique SHA-256 digests, all with valid payload CRC32 and 466x466
dimensions. Four contain all three hand records: 25515001.bin (WF 0A04)
and D32429001.bin, D32438001.bin, D32474001.bin (WF 0C04).
The 0C04 files also use 20-byte element records (not 24 bytes).
Only the established 0A04 format is emitted.

Across those 12 hand records: types 0x0501/0x0601/0x0701, frame count 1,
center X/Y at +8/+10, probable local pivot at +12/+14, value 900 at +16
and zero at +18. PA resources use mode 0x1e and RGB565/alpha mode 2.
The tile table contains ceil(w/30)*ceil(h/30)+1 signed corrections;
average is floor(compressed_size/(tile_count+1)). Every reference hand
resource ends exactly at the next resource with this calculation.
Independently decoded repeat/opaque-literal tiles contain 31x31 pixels;
all 2697 comparable adjacent overlap pixels agree (ignoring RGB when
alpha is zero). Some vendor token forms remain undecoded. The generated
encoder uses only alpha/RGB565 repeat tokens already observed in hands.
The 90-degree conversion maps upward editor sprites into right-pointing
hand resources, using observed pivot and 900 convention. Rotation
interpretation and firmware acceptance are hypotheses until watch-tested.

No vendor BIN, images, or glyph assets are needed or bundled. Digital
mode is byte-for-byte unchanged. Analog-only hides the existing digital
hour/minute strips (retains their known descriptors); hybrid preserves
the user's digital visibility settings. Hand entries precede thumbnail.
The existing background-only standard PA thumbnail is retained; its
analog behavior is unverified. The preview center cap is not separately
emitted. No changes to BLE transfer protocol or firmware checks.

First analog quick upload shows a one-time experimental consent dialog.
Use default settings, simple background and center pivot first. Test
Analog with second hand, wait at least one minute, verify all hands
independently move and point to correct time. Then test Hybrid and
two-hand mode. If display is wrong or transfer fails, stop and upload
a known working Digital design or restore using official Aolon app.
Do not keep retrying a failed analog binary. Keep v0.9.4 APK for recovery.

Host test: compile pure Java core and tools as in V092-TEST.md, adding
AnalogDesign.java and AnalogDial.java, then run AnalogDialSelfTest,
NativeDialSelfTest and AnalogDesignSelfTest. These check rotated pixels,
pivot mapping, 18 generated hand variants, all tile pixels and offsets,
metadata, CRC, corruption rejection, digital identity and simulated
transfer. Android compilation and actual watch operation are unverified.
