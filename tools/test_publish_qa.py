import json
from pathlib import Path
import tempfile
import unittest
from publish_qa import build_report, EXPECTED


class ReportTests(unittest.TestCase):
    sha = "a" * 40

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.folder = self.root / "local-test"
        self.folder.mkdir()

    def write(self, rows, status="passed", sha=None, scope="baseline"):
        (self.folder / "summary.json").write_text(json.dumps({"commit": sha or self.sha, "scope": scope, "status": status, "stages": rows}))

    def rows(self, scope):
        return [{"stage": name, "status": "passed", "exit_code": 0} for name in EXPECTED[scope]]

    def report(self, scope="baseline", secrets=()):
        return build_report(self.root, self.sha, scope, "12", secrets)

    def test_all_scopes_pass(self):
        for scope in EXPECTED:
            with self.subTest(scope=scope):
                self.write(self.rows(scope), scope=scope)
                self.assertIn("— PASS\n", self.report(scope))

    def test_partial_cannot_pass(self):
        self.write(self.rows("baseline")[:-1])
        self.assertIn("FAIL / INCOMPLETE", self.report())

    def test_wrong_commit_cannot_pass(self):
        self.write(self.rows("baseline"), sha="b" * 40)
        self.assertIn("FAIL / INCOMPLETE", self.report())

    def test_nonzero_exit_cannot_pass(self):
        rows = self.rows("baseline")
        rows[-1]["exit_code"] = 1
        self.write(rows)
        self.assertIn("FAIL / INCOMPLETE", self.report())

    def test_failure_excerpt_and_redaction(self):
        rows = self.rows("baseline")[:6]
        rows[-1].update(status="failed", exit_code=1)
        self.write(rows, status="failed")
        (self.folder / "build.log").write_text("ordinary line\nCompiler error: missing symbol private-secret ghp_abcdef1234\n" + "error: more\n" * 100)
        report = self.report(secrets=["private-secret"])
        self.assertIn("`build`", report)
        self.assertIn("missing symbol [REDACTED] [REDACTED]", report)
        self.assertNotIn("ordinary line", report)
        self.assertNotIn("private-secret", report)
        self.assertEqual(report.count("    error:"), 19)

    def test_no_evidence_cannot_pass(self):
        self.assertIn("FAIL / INCOMPLETE", self.report())


if __name__ == "__main__":
    unittest.main()
