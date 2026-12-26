# v0.6.1 template background generator (experimental)

This update keeps the v0.5 transfer implementation and original-file allowlist.
Only an in-memory file generated from a SHA-256-verified 22308001.bin template
can use the custom installation path. The other original BIN remains supported
for unmodified installation. Exported custom files are not accepted by the
original-file picker; regenerate after app restart.

Choose original 22308001.bin using Select original .bin watch face, choose a
photo or preset in the editor, and tap Generate custom background dial.
Optional: export the generated BIN. Connect to your GTR 3, run the firmware
and capability queries and then install the generated file. Read the warning.
Keep your original APK/BIN and the official app available for recovery.
The first custom dial test may fail or leave the downloadable slot blank.

The generator only replaces the first 466 x 466 PA image. Existing dynamic
elements, original thumbnail, file ID and unknown metadata are preserved.
v0.6.1 replaces the v0.6 940-byte literal rows with alpha + RGB565 repeated-color
tokens (observed in the original PA resource). Transparent corners are encoded
explicitly and visible horizontal spans are sampled at up to 8 pixels per color.
This trades image detail for much shorter rows. Row offsets are recalculated.
Resource pointers, the inner and outer lengths and the outer CRC32 are updated.
The 199479-byte result is below the observed 1572864-byte capacity.
The user's v0.6 transfer succeeded but the picture did not appear; the cause
is not proven. Actual rendering and firmware acceptance of this variant remain
untested. The original thumbnail and ID are still unchanged.
The preview above the editor is illustrative, not the original dynamic layout.

Host test (JDK 17, from repository root):
```
javac -d custom-test-out app/src/main/java/com/example/aolonfaces/DialTransfer.java app/src/main/java/com/example/aolonfaces/CustomDial.java tools/DialTransferSelfTest.java tools/CustomDialSelfTest.java
java -cp custom-test-out com.example.aolonfaces.CustomDialSelfTest path/to/22308001.bin
```
Tests check actual original row framing, generated pixel values, offsets, CRC,
retained resources, rejection of corrupted files and simulated transmission.
No Android build or physical watch test is performed by this self-test.

## v0.6.2 adaptive encoding

The v0.6.1 hardware test displayed the selected logo but with horizontal
pixelation. This update replaces fixed 8-pixel sampling with exact RGB565 runs,
then merges the lowest-cost adjacent runs only if a row would exceed 244 bytes.
Short rows are split without changing pixels to bound signed row offsets.
The token format, alpha mask, byte order, original dynamic assets and transfer
engine are unchanged. Solid-color logos can retain one-pixel detail. Complex
photographs may still be approximated. File size varies by image.
The cause of the reported color difference has not been isolated; this is not
a calibrated color correction. Real watch rendering needs testing again.
