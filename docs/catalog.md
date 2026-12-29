# Offline product catalogs

In **Meals → Barcode catalog**, choose [**Scan barcode**](scanning.md), **New product** or **Import**. The same catalog is available from a blank food form. A search accepts a name, brand or 4–14 digit product code. Daynest treats codes as text, including leading zeros. Select a product to change the serving amount and meal group, edit its label or remove it. Changes leave previous diary and meal snapshots intact.

**Export** writes a UTF-8 Daynest v1 JSON file. Choose a private device location. The system picker requests local files only. Other file managers control their own storage. The file contains the products in plain text, including brands, codes, label values and source. Anyone with the file can read it. Diary dates, goals, meals, check-ins and water are excluded. There is no full backup yet.

**Import** previews additions, duplicates and invalid external records. The first valid occurrence of a barcode wins. Existing records always win over imports. Cancel to discard the preview. A structural error or unsupported Daynest version rejects the file. Confirmation adds missing products in one database transaction. Current mobile limits are 10,000 input rows, 10,000 stored products and 16 MiB after optional gzip decompression. A personal file is never sent to a lookup service.

## Supported files

| File | How to use it |
| --- | --- |
| Daynest catalog JSON v1 | Import directly. Keep a copy before uninstalling the app. |
| [Open Food Facts export](https://github.com/openfoodfacts/openfoodfacts-exports) | Import a small UTF-8 CSV or TSV extract, optionally gzipped. For a large download use the desktop tool below. |
| [USDA FoodData Central Branded Foods](https://fdc.nal.usda.gov/download-datasets/) | Download the **Branded Foods CSV ZIP** and convert it first. The app does not read the full ZIP or the USDA JSON format. |
| [Fictional sample TSV](../tools/fixtures/sample-foods.tsv) | Copy to Downloads. In an empty catalog, expect three new products, one duplicate and one invalid row. |

Open Food Facts needs `code`, `product_name` and `energy-kcal_100g`. Optional columns are `brands`, `proteins_100g`, `carbohydrates_100g` and `fat_100g`. Missing macros remain unknown. Rows with missing kcal or unusable barcodes are skipped. A kJ value is never treated as kcal. Preserve codes as text if editing an extract. Check the label before logging because [the 100 g fields can also describe 100 ml](https://github.com/openfoodfacts/openfoodfacts-server/blob/main/html/data-fields.txt). This also applies to [USDA branded data](https://fdc.nal.usda.gov/GBFPD_Documentation/).

## Make a smaller pack on a computer

Use Python 3.10+ from the Android project directory. These commands read local files with the standard library. They neither fetch data nor overwrite existing output. Use the actual downloaded filename and a new output filename. On Windows, `py -3` also works in place of `python`.

```sh
python tools/catalog_pack.py off tools/fixtures/sample-foods.tsv daynest-catalog-demo.json --country en:demo
python tools/catalog_pack.py off products.csv.gz daynest-catalog-region.json --country en:france --limit 5000
python tools/catalog_pack.py usda branded.zip daynest-catalog-brand.json --brand "Example" --limit 1000
python tools/test_catalog_pack.py
```

Use `--brand` to match part of a brand. Optional `--country` matches an Open Food Facts `countries_tags` value. The limit is a ceiling, not a popularity ranking. The Open Food Facts tool keeps the first valid match for a code. The USDA tool selects up to the requested number of matching codes, finds the newest publication date for each and joins food, nutrient, branded_food and food_nutrient by ID. Missing energy or invalid values can leave fewer results. See [USDA field descriptions](https://fdc.nal.usda.gov/docs/Download_Field_Descriptions_Oct2020.pdf).

Keep source files under ignored `imports/` and exports under `exports/`. Transfer the resulting JSON to the phone and open it through **Import**. No public dataset ships with Daynest. The example uses invented products. Public datasets can change format. Verify results on a small selection first.

## Portable example

```json
{"daynestCatalog":1,"products":[{"code":"00000042","name":"Almond oats","brand":"Nest Kitchen","basis":"G100","origin":"PERSONAL","kcal":380,"protein":14,"carbs":55,"fat":11}]}
```

Basis values are `SERVING`, `G100`, `ML100` or `LABEL100`. The latter means 100 g or 100 ml as printed on the package. Origins are `PERSONAL`, `OPEN_FOOD_FACTS` and `USDA`. A personal product filled from a reviewed label has the optional boolean field `reviewedLabel` set to `true`. Older v1 readers skip this flag and treat it as manual entry. Corrections preserve the source in this version. Omit unknown macros. Use numbers for nutrients and strings for codes. A product name can contain up to 120 characters and a brand up to 80.

Data from Open Food Facts is credited to Open Food Facts contributors under ODbL 1.0. Before sharing any derived catalog review [its attribution and share-alike conditions](https://support.openfoodfacts.org/help/en-gb/12-api-data-reuse/94-are-there-conditions-to-use-the-api). USDA products are sourced from [FoodData Central](https://fdc.nal.usda.gov/).
