import unittest
from verify_gametest_markers import missing_markers

class MarkerTests(unittest.TestCase):
    def setUp(self):
        self.manifest = {"common": ["district_test", "runtime_pack_loaded"], "framedblocks": ["runtime_pack_loaded expected=framedblocks"], "tacz": ["tacz_operator_probe"]}

    def test_prefix_is_not_evidence(self):
        self.assertEqual(missing_markers("CV_GT_PASS district_test_extra\nCV_GT_PASS runtime_pack_loaded\n", self.manifest, "baseline"), ["district_test"])

    def test_full_profile(self):
        log = "[Server thread/INFO]: CV_GT_PASS district_test\nCV_GT_PASS runtime_pack_loaded expected=framedblocks\n"
        self.assertEqual(missing_markers(log, self.manifest, "framedblocks"), [])
        self.assertEqual(missing_markers(log, self.manifest, "tacz"), ["tacz_operator_probe"])

    def test_wrong_mod(self):
        log = "CV_GT_PASS district_test\nCV_GT_PASS runtime_pack_loaded expected=framedblocks_extra\n"
        self.assertEqual(missing_markers(log, self.manifest, "framedblocks"), ["runtime_pack_loaded expected=framedblocks"])

    def test_empty_and_duplicate_manifest(self):
        for common in ([], ["x", "x"]):
            with self.assertRaises(ValueError):
                missing_markers("", {"common": common}, "baseline")

    def test_no_steps(self):
        self.assertEqual(missing_markers("", self.manifest, "baseline"), self.manifest["common"])

if __name__ == "__main__":
    unittest.main()
