import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile
from catalog_pack import off, usda


class PackTest(unittest.TestCase):
    def test_off_filter_and_duplicates(self):
        source = Path(__file__).parent / "fixtures" / "sample-foods.tsv"
        self.assertEqual(len(off(source, 10, "", "en:demo")), 3)
        self.assertEqual(off(source, 10, "nest", "")[0]["code"], "00000042")
        self.assertEqual(off(source, 10, "", "en:unknown"), [])

    def test_usda_join_picks_latest_and_preserves_missing_values(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "branded.zip"
            with ZipFile(path, "w") as archive:
                archive.writestr("release/nutrient.csv", "id,name,unit_name\n9,Energy,KCAL\n3,Protein,G\n8,Energy,kJ\n")
                archive.writestr("release/branded_food.csv", "fdc_id,brand_owner,gtin_upc\n1,Demo,00001122\n2,Demo,00001122\n3,Other,11111111\n")
                archive.writestr("release/food.csv", "fdc_id,description,publication_date\n2,Oats,2026-01-02\n1,Old,2025-10-01\n3,Flakes,2026-01-01\n")
                archive.writestr("release/food_nutrient.csv", "fdc_id,nutrient_id,amount\n2,9,385\n2,3,15\n2,8,1610\n1,9,350\n3,9,275\n")
            self.assertEqual(usda(path, 10, "demo"), [
                dict(code="00001122", name="Oats", brand="Demo", origin="USDA", basis="LABEL100", kcal=385, protein=15)
            ])


if __name__ == "__main__":
    unittest.main()
