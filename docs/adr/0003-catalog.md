# 3. Offline barcode catalog and transfer

Proposed. People need a reusable catalog independent of diary records. Manual records and corrections take priority over imports.

Use a new version of the existing private SQLite database. Keep a product keyed by its exact digit string. Store name, brand, energy, optional macros, basis and provenance. Write serving snapshots to the diary. Read only a page of search results. Upgrade in place and leave existing diary tables untouched.

Use Android's document picker with local-only requests for explicit reads and writes. Export only products as versioned UTF-8 JSON. This preserves leading zeros and missing values without spreadsheet interpretation. Also accept bounded Open Food Facts extracts. Preview validated products in memory, show conflicts and skipped rows, and add only missing codes in a transaction with explicit confirmation. Dismissing the preview discards it. A fresh picker action is required after process death. Never contact a hosted catalog.

Large global downloads are impractical as a mobile default. Revisit streaming to a staging database when measured catalog sizes exceed these limits. Verify with the [catalog tests](../../app/src/test/kotlin/com/emirkuljanin/daynest/CatalogTest.kt).
