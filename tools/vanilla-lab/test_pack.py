import json
import re
import tempfile
import unittest
import zipfile
from pathlib import Path
from build_pack import build, MODELS

class PackTests(unittest.TestCase):
    def test_reproducible_and_complete(self):
        with tempfile.TemporaryDirectory() as directory:
            a=Path(directory)/"a.zip";b=Path(directory)/"b.zip"
            self.assertEqual(build(a),build(b))
            self.assertEqual(a.read_bytes(),b.read_bytes())
            with zipfile.ZipFile(a) as archive:
                self.assertIsNone(archive.testzip())
                self.assertEqual(json.loads(archive.read("pack.mcmeta"))["pack"]["pack_format"],34)
                overrides=json.loads(archive.read("assets/minecraft/models/item/paper.json"))["overrides"]
                ids=[row["predicate"]["custom_model_data"] for row in overrides]
                self.assertEqual(ids,sorted(set(ids)))
                for row in overrides:
                    name=row["model"].split("/")[-1]
                    model=json.loads(archive.read("assets/ndlab/models/item/"+name+".json"))
                    self.assertTrue(model["elements"])
                    self.assertTrue(archive.read("assets/ndlab/textures/item/"+name+".png").startswith(b"\x89PNG\r\n\x1a\n"))
                    for element in model["elements"]:
                        self.assertTrue(all(0<=a<b<=16 for a,b in zip(element["from"],element["to"])))
    def test_java_catalog_matches_pack(self):
        java=(Path(__file__).parent/"src/main/java/dev/cyberspace/lab/LabRules.java").read_text(encoding="utf-8")
        declared={key.lower():int(value) for key,value in re.findall(r'([A-Z]+)\((710\d{3}),',java)}
        self.assertEqual(declared,{key:entry[0] for key,entry in MODELS.items()})
if __name__=="__main__":
    unittest.main()
