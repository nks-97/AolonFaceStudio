# v0.9.8.2 — Charcoal Analog ready-made BIN import

Gallery > Import ready-made BIN > select the supplied `Aolon-Charcoal-Analog.bin`
> review Finish > Upload to watch. The first upload requires an experimental
compatibility acknowledgement. Normal automatic firmware, capability, MTU
and capacity checks still apply; the exact selected bytes are sent unchanged.

The import is intentionally limited to the SHA-256 of the supplied file.
Arbitrary third-party BINs are not accepted. Existing editor designs remain
independent and unchanged. The imported preview uses illustrative live values;
the installed dial is not an editable project. Leaving Finish clears the import
selection. No original BIN is required.

The dial was independently generated from the existing ExtraDial compiler,
with generated glyphs, geometric numeral art and hand sprites. The standalone
day descriptor was obtained by removing the shared month descriptor and
adjusting offsets, length and CRC. The inverse transform exactly reconstructs
the validated core. Day-only type 0x0304 is present in reference 25515001.bin.
Battery and steps are experimental live readings; the percent and shoe are
static decoration. The physical watch has not yet been tested.

Host tests: compile pure-Java core and tools/*.java, then run
`com.example.aolonfaces.PreparedDialSelfTest <path to supplied BIN>`.
The test checks exact admission, rejection after corruption and CRC repair,
and transfer reconstruction, early/late ACKs, resume and timeout. Retain a
working face for recovery. Android build and real device validation pending.
