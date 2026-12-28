"""Make a small Daynest catalog from a local public download. No network access."""
import argparse
import csv
import gzip
import io
import json
import math
from pathlib import Path
from zipfile import ZipFile


def text(value, length):
    clean = " ".join((value or "").split())
    if len(clean) > length or any(ord(ch) < 32 or 127 <= ord(ch) <= 159 for ch in clean):
        raise ValueError("Invalid text")
    return clean


def product(code, name, brand, source, values):
    code = (code or "").strip()
    if not code.isascii() or not code.isdigit() or not 4 <= len(code) <= 14:
        return None
    try:
        p = dict(code=code, name=text(name, 120), brand=text(brand, 80),
                 origin=source, basis="LABEL100")
        for key, raw in values.items():
            if raw and raw.strip():
                number = float(raw.replace(",", "."))
                if not math.isfinite(number) or not 0 <= number <= 999999:
                    return None
                p[key] = number
    except ValueError:
        return None
    return p if p["name"] and "kcal" in p else None


def off(source, limit, brand, country):
    opener = gzip.open if source.suffix.lower() == ".gz" else open
    fields = {"kcal": "energy-kcal_100g", "protein": "proteins_100g",
              "carbs": "carbohydrates_100g", "fat": "fat_100g"}
    selection = {}
    with opener(source, "rt", newline="", encoding="utf-8-sig") as stream:
        header = stream.readline()
        stream.seek(0)
        rows = csv.DictReader(stream, delimiter="\t" if "\t" in header else ",")
        if not {"product_name", "code", "energy-kcal_100g"} <= set(rows.fieldnames or []):
            raise ValueError("Expected an Open Food Facts product CSV or TSV")
        for row in rows:
            if country and country not in (row.get("countries_tags") or "").split(","):
                continue
            if brand not in (row.get("brands") or "").casefold():
                continue
            p = product(row["code"], row["product_name"], row.get("brands"), "OPEN_FOOD_FACTS",
                        {key: row.get(column) for key, column in fields.items()})
            if p:
                selection.setdefault(p["code"], p)
            if len(selection) >= limit:
                break
    return list(selection.values())


def table(archive, filename, required):
    names = [n for n in archive.namelist() if n.split("/")[-1] == filename]
    if len(names) != 1:
        raise ValueError("Expected one " + filename + " in the Branded Foods CSV ZIP")
    with archive.open(names[0]) as binary, io.TextIOWrapper(binary, "utf-8-sig", newline="") as stream:
        rows = csv.DictReader(stream)
        if not required <= set(rows.fieldnames or []):
            raise ValueError("Unexpected columns in " + filename)
        yield from rows


def usda(source, limit, brand):
    # Read tables in place. Bound the join by the first matching GTINs, retaining newer revisions.
    with ZipFile(source) as archive:
        wanted = {("energy", "kcal"): "kcal", ("protein", "g"): "protein",
                  ("total lipid (fat)", "g"): "fat", ("carbohydrate, by difference", "g"): "carbs"}
        nutrients = {}
        for n in table(archive, "nutrient.csv", {"id", "name", "unit_name"}):
            key = wanted.get((n["name"].strip().lower(), n["unit_name"].strip().lower()))
            if key:
                nutrients[n["id"]] = key
        if "kcal" not in nutrients.values():
            raise ValueError("No kcal nutrient in nutrient.csv")
        candidates = {}
        codes = set()
        for b in table(archive, "branded_food.csv", {"fdc_id", "gtin_upc"}):
            label = b.get("brand_name") or b.get("brand_owner") or ""
            code = b["gtin_upc"].strip()
            if brand not in label.casefold() or b.get("discontinued_date"):
                continue
            if not (code.isascii() and code.isdigit() and 4 <= len(code) <= 14):
                continue
            if len(codes) < limit or code in codes:
                candidates[b["fdc_id"]] = (code, label)
                codes.add(code)
        current = {}
        for row in table(archive, "food.csv", {"fdc_id", "description", "publication_date"}):
            key = row["fdc_id"]
            if key in candidates:
                code, label = candidates[key]
                version = (row["publication_date"], int(key))
                if code not in current or version > current[code][0]:
                    current[code] = (version, key, row["description"], label)
        amounts = {entry[1]: {} for entry in current.values()}
        for row in table(archive, "food_nutrient.csv", {"fdc_id", "nutrient_id", "amount"}):
            key = row["fdc_id"]
            nutrient = nutrients.get(row["nutrient_id"])
            if nutrient and key in amounts:
                amounts[key][nutrient] = row["amount"]
        result = []
        for code, (_, key, name, label) in current.items():
            p = product(code, name, label, "USDA", amounts[key])
            if p:
                result.append(p)
        return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("format", choices=["off", "usda"])
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--brand", default="", help="Match part of the brand name")
    parser.add_argument("--country", default="", help="Open Food Facts country tag, e.g. en:france")
    parser.add_argument("--limit", type=int, default=5000)
    args = parser.parse_args()
    if not 1 <= args.limit <= 10000:
        parser.error("Use a limit between 1 and 10000")
    if args.format == "usda" and args.country:
        parser.error("--country is for Open Food Facts")
    csv.field_size_limit(8 * 1024 * 1024)
    brand = args.brand.casefold()
    if args.format == "off":
        items = off(args.source, args.limit, brand, args.country)
        credit = "Open Food Facts contributors, ODbL 1.0, https://world.openfoodfacts.org"
    else:
        items = usda(args.source, args.limit, brand)
        credit = "USDA FoodData Central, https://fdc.nal.usda.gov/"
    if not items:
        parser.error("No matching products with valid codes and kcal. Check the input and filters.")
    with args.output.open("x", encoding="utf-8") as out:
        json.dump(dict(daynestCatalog=1, attribution=credit, products=items), out, ensure_ascii=False)
    print(f"Wrote {len(items)} products. Review values before logging.")


if __name__ == "__main__":
    main()
