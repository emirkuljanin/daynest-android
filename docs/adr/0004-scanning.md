# 4. Offline barcode and nutrition label capture

Proposed. A scan must work without a first-run download or a lookup service. Preserve manual entry on every device and make review mandatory.

Use CameraX for permission-gated, lifecycle-bound preview with latest-frame analysis. Decode retail codes with ZXing-C++. Validate the check digit before lookup. Preserve the original code, prefer the exact product and try equivalent UPC and EAN representations only when the exact key is missing. Treat an unknown code as a draft. Never open a scanned link.

Use Tesseract4Android with the English tessdata_fast model bundled in the APK. Let users isolate a nutrition column and correct orientation before recognition. Work on in-memory images, extract positioned words and propose editable values. Leave ambiguous fields blank. The app must not store camera images, log recognized values or request internet access.

This increases download size and adds native dependencies. Revisit the libraries if device performance, binary compatibility or privacy checks fail. Google [documents ML Kit metrics](https://developers.google.com/ml-kit/terms), which fall outside the app's zero-egress requirement. Hosted lookups would also reveal product choices.

See [scanner behaviour and verification](../scanning.md) and [rule tests](../../app/src/test/kotlin/com/emirkuljanin/daynest/ScanTest.kt).
