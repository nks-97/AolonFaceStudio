# v0.9.6 — Element visibility and dial marks

Designer > Elements > Visible on watch: select each of the five existing
digital groups, each analog hand, and dial marks. Digital mode excludes
analog hands; Analog mode excludes digital hour/minute. Choose Hybrid for
arbitrary combinations. Unchecking a digital group produces transparent
glyph resources in the existing verified nine-entry digital core. Unchecked
hands are omitted from the analog extension; hand type IDs stay tied to
hour/minute/second even when earlier hands are omitted. No source BIN is
required. Hide all optional elements for a photo-only design.

Designer > Styles > Dial marks: 14 styles plus None, twelve colors, radius
175–221 px, size 60–140%. Both preview and generated background use the
same draw path. No hard-coded ticks remain in preset backgrounds. Existing
marks embedded in imported photos cannot be removed by the app. The toggle
remembers the chosen style. Gallery snapshots retain these settings in
memory; they still do not survive restart.

Hardware test: first upload ordinary digital and three-hand analog faces;
then uncheck steps/date/weekday, turn off dial marks on a gradient, upload
a two-hand analog design, then test single-hand and mixed Hybrid designs.
Test photo-only mode last. Verify the real watch rather than the preview.
Individual hand omission combinations are new and still need firmware
testing. Restore a working v0.9.5 face if unexpected behavior occurs.

Host checks: compile pure Java sources and all tools tests (JDK 17). Run
VisibilitySelfTest, AnalogDesignSelfTest, AnalogDialSelfTest and
NativeDialSelfTest without any input files. VisibilitySelfTest covers 288
generated combinations, every analog hand subset and all 32 digital
subsets in Hybrid, verifies actual descriptor IDs, decoded glyph alpha
and 15 distinct mark geometry choices with bounds. Existing reference-
based image, font, layout, element and transfer tests also pass. MainActivity
passes Java syntax parsing; Android SDK/APK build and UI rendering are
not available in the host environment.
