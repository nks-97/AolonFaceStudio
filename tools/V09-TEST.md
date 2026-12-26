# v0.9 live digital clock fonts (experimental)
- Select original `22308001.bin`, choose a photo/preset, and use the existing element editor.
- Choose Original, Thin, Regular, Bold, Serif, Mono, or import a local TTF/OTF (8 MB limit).
- Horizontal, Stacked and Minimal are position/size presets for the existing live hour/minute groups. No added colon.
- Generate custom watch face after each edit, run both Bluetooth queries, install, then verify on the watch.
- First test a built-in font at 100% with white clock digits. Test imported fonts and other sizes separately.
- Keep v0.8 APK/source and official app available to restore the dial if needed.
- Only the ten numeric frames (3..12) in the two verified digit strips are replaced. Symbols 0..2 and 13 retain their existing row bytes. Other resources are unchanged by the font stage.
- Font masks are rasterized on Android, quantized to 16 alpha levels, and encoded as repeat tokens. The font preview is approximate. Original restores the v0.8 glyphs; selected font is not saved across app restart.
- Analog hands, 12/24-hour selection, independent font families per element, new separators, and font persistence are not implemented.
- Host test verifies synthetic masks, not Android Typeface rasterization or actual watch rendering.
- From repository root (Bash):
```
javac -d test-out app/src/main/java/com/example/aolonfaces/{CustomDial,DialTransfer,DialLayout,ElementLayout,FontDial}.java tools/{DialTransferSelfTest,CustomDialSelfTest,DialLayoutSelfTest,ElementLayoutSelfTest,FontDialSelfTest}.java
java -cp test-out com.example.aolonfaces.FontDialSelfTest /path/to/22308001.bin
```
