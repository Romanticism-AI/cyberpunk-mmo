import json
from pathlib import Path
import sys
import tempfile
import unittest
from validate_local import run_plan, stages


class LocalValidationTests(unittest.TestCase):
    def execute(self, plan):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            summary = {"status": "running", "stages": []}
            code = run_plan(root, root, plan, summary)
            return code, json.loads((root / "summary.json").read_text()), sorted(p.name for p in root.glob("*.log"))

    def test_success(self):
        code, result, logs = self.execute([("first", [sys.executable, "-c", "print('ok')"])])
        self.assertEqual((code, result["status"], logs), (0, "passed", ["first.log"]))

    def test_failure_stops(self):
        code, result, logs = self.execute([("first", [sys.executable, "-c", "raise SystemExit(9)"]), ("second", [sys.executable, "-c", "print('not reached')"])])
        self.assertEqual((code, result["failed_stage"], logs), (1, "first", ["first.log"]))
        self.assertEqual(result["stages"][0]["exit_code"], 9)

    def test_missing_executable(self):
        code, result, logs = self.execute([("missing", ["nd-nonexistent-executable-42"])])
        self.assertEqual((code, result["stages"][0]["exit_code"]), (1, 127))

    def test_scope_and_marker_order(self):
        core = [name for name, _ in stages("core", ["gradle"])]
        full = [name for name, _ in stages("headless", ["gradle"])]
        baseline = [name for name, _ in stages("baseline", ["gradle"])]
        self.assertEqual(baseline, full[:full.index("framedblocks-resolve")])
        self.assertEqual(baseline[-1], "baseline-markers")
        self.assertEqual(core, ["core", "python-tests"])
        for profile in ("baseline", "framedblocks", "tacz"):
            self.assertLess(full.index(profile + "-gametest"), full.index(profile + "-markers"))
        self.assertLess(full.index("build"), full.index("baseline-gametest"))


if __name__ == "__main__":
    unittest.main()
