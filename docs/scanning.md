# Scanning a product offline

Open **Meals → Barcode catalog → Scan barcode**. The first camera request follows **Use camera**. If permission is denied, use **Return to manual entry**. Android 9 and later can also choose a local image without camera permission. The system picker requests local files. Use a trusted on-device folder because other file providers control their own storage.

- Point at one EAN-8, EAN-13, UPC-A, UPC-E or ITF-14 code. A valid check digit is required for scans. Find the exact digits in the personal catalog first, then check equivalent zero-padded codes and expanded UPC-E digits. Keep leading zeros. A catalog key contains digits alone. Skip an eight-digit fallback if EAN-8 and UPC-E could identify different products. A match opens the amount and meal editor. Nothing is logged until **Add to diary**.
- A miss opens a new product with its barcode filled in. Type its details or tap **Scan nutrition label**. Use an upright English panel in even light. Rotate the image if needed, then adjust the two pairs of sliders to isolate the nutrient names and a single column of values. Tap **Read selected area**.
- Check calories, protein, carbohydrate and fat. The reader accepts kcal or a Calories line, grams and decimal points or commas. Values with three digits after the separator are ambiguous and stay blank. It skips kilojoule-only energy and can miss unclear values. It only fills blank fields. Check the package, correct errors, give the food a name, select the serving basis and tap **Save product**. A missing macro remains unknown. The catalog identifies products filled from a label as **Reviewed label scan**. Manual entries and imported foods retain their own source. Close without saving to discard a draft.
- The camera and image picker are optional. A blurry code or an unsupported panel may require manual entry. No results are fetched remotely. The app uses images in memory and stores only the bundled English model in its private no-backup folder for recognition. A selected source file stays in its original location.

## Verification

Use fictional data. Disconnect before installing on a fresh profile. Try one unknown code, decline the camera permission, enter details manually and cancel. Retry with the camera or a local file. Read a panel with 380 kcal, 14 g protein, 55 g carbohydrate and 11 g fat per 100 g. Correct a field, confirm units and save. Restart and scan the same code. At 50 g expect 190 kcal if the original energy was kept. Check that returning without adding leaves the diary unchanged.

Try glare, two codes, mixed columns, a blank photo, closing during recognition, backgrounding, rotating and resizing. Check that no camera stays open after dismissal and that typed values survive. Test a physical device before accepting the camera path. Separately inspect packaged permissions, resolved dependencies, network activity with connectivity available, system services and delayed activity after reconnecting. Record limits with the [build results](status.md).

## Dependencies and notices

[ADR 0004](adr/0004-scanning.md) records the choice of local readers. [Versions](../gradle/libs.versions.toml) are pinned. The universal debug APK includes native libraries for multiple architectures. The [license files](../app/src/main/assets/licenses) are bundled in the APK.

| Component | Source and provenance |
| --- | --- |
| CameraX | [AndroidX Camera](https://developer.android.com/media/camera/camerax), 1.7.0 |
| ZXing-C++ | [Android wrapper](https://github.com/zxing-cpp/zxing-cpp/tree/v3.2.2/wrappers/android), 3.2.2, Apache-2.0 |
| Tesseract4Android | [Library](https://github.com/adaptech-cz/Tesseract4Android/tree/4.9.0), 4.9.0, Apache-2.0. Only this module resolves through JitPack. Includes Tesseract, Leptonica, PNG and JPEG components. |
| English recognition data | [Unmodified eng.traineddata](https://github.com/tesseract-ocr/tessdata_fast/blob/87416418657359cb625c412a48b6e1d6d41c29bd/eng.traineddata), Apache-2.0. SHA-256 `7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2`. |

This software is based in part on the work of the Independent JPEG Group.
