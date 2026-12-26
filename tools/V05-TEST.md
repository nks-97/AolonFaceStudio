# v0.5 experimental GTR 3 dial installation

The release supports only the two original files with SHA-256 hashes recorded
in DialTransfer.java and the tested firmware AB503AV001161, 466 x 466 dial
capabilities, 1.5 MiB reported capacity, compatibility level 2 and MTU 247.

Connect, run Test GTR 3 protocol, run Query watch face capabilities, select
an original .bin, then tap Install Watch Face (experimental). The confirmation
warns that the downloadable dial may be erased. Use 22308001.bin first.
Charge the watch and keep it close. Stop the official Aolon app before testing;
do not rotate the phone, leave Face Studio or disconnect during the transfer.
If it fails, copy the service report before reconnecting and restore a dial
using the official app. Restoration is not guaranteed. Do not keep retrying.

Protocol basis: the provided Aolon 1.0.9.5 APK's recoverable DEX bytecode
(prepare command, indexed section encoding, 4096-byte boundary detection,
reply handler and full-file reader) and public related-device notes:
https://github.com/davidbuzz/RyzeWaveWatch/blob/main/docs/watch_features_research.md

The GTR 3 upload channel mapping, timing and behavior are not hardware verified.
The patch uses the classic command and bulk channels 33F1 and 34F1, respectively.
The maximum section data at MTU 247 is 241 bytes (244 including section header).
Local write progress is not proof of watch-side installation; only a completion
notification sets the progress to 100%, and the watch display must still be checked.
The app never sends firmware commands. No original vendor files are bundled.

## Host-side protocol simulation

From the project root, using JDK 17 (paths to original binaries as appropriate):

```
javac -d transfer-test-out app/src/main/java/com/example/aolonfaces/DialTransfer.java tools/DialTransferSelfTest.java
java -cp transfer-test-out com.example.aolonfaces.DialTransferSelfTest path/to/22308001.bin path/to/25519001.bin
```

The simulation verifies reconstruction of both files, packet lengths, early/late
notifications, an example resume, timeout and corrupt file rejection. It does not
test Android's BLE stack or the real watch. Use GitHub Actions to compile the APK.
