# Daynest behaviour

**Today** shows a local date, remaining or logged energy, macros, four meal groups and water. When the total exceeds the goal, show the overage. Do not imply that a blank target is zero. Unknown nutrition is displayed as a dash. The calendar offers today and the previous six local dates.

**Diary** lets people create, edit, move and remove servings, then save all entries from a meal section as a named recipe with a yield. A user may leave macros blank. If any item lacks a value, the corresponding total is unknown. Store snapshots so changing one day cannot change another.

**Meals** offers reusable combinations and recent foods. Search by meal, ingredient or food name. Logging a fraction of a recipe scales each ingredient by logged servings divided by yield. Round only for display. For a recipe totalling 250 kcal across two servings, logging half a serving adds 62.5 kcal.

**Goals** stores editable calorie, macro and hydration targets. Optional GLP-1 support highlights protein and water and offers a daily appetite check-in. Enabling support leaves the user's targets unchanged. No dosing or medication-based goal advice.

**Adaptive layout** uses one primary surface on small windows. At 720 dp or wider show paired content. At 1000 dp or wider with enough height, offer rail navigation. Separating folds take precedence over width thresholds. Check both flat and folded windows, text scaling and keyboard access.

**Barcode catalog** opens from Meals and an empty food form. Create, find, correct and remove products offline. Keep the barcode fixed when editing. Use the label basis to scale the amount at logging time. Review imports first and never overwrite an existing record. The [portable catalog](catalog.md) contains products only and can be transferred through a local file. Do not include diary entries, personal goals or check-ins.

The proof of concept still calls for local camera scanning. Preserve leading zeros in barcodes. Let a person correct a missing product manually or review an on-device label read. No remote lookups or SDK metrics. Check for uploads separately from offline operation. Evaluate ZXing-C++ and Tesseract with bundled language files before committing to a scanner.
