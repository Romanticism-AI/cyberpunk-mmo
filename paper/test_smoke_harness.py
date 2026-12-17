"""Offline regressions for the acceptance harness; no Minecraft binary launched."""
import tempfile
import unittest
from pathlib import Path
from smoke_server import verify_runtime_log

class RuntimeLogTest(unittest.TestCase):
    def check_log(self,line,ok):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/"test.log"
            p.write_text(line+"\n",encoding="utf-8")
            if ok:verify_runtime_log(p)
            else:
                with self.assertRaises(RuntimeError):verify_runtime_log(p)
    def test_success_and_expected_refusals(self):
        for line in ["ND_PAPER_ACTIVE (migration, not release)","ND_PAPER_PHYSICAL_AUDIT_PASS cells=54046",
                     "Bind refused: audit, whitelist, chunks, markers or housing incomplete","ND_PAPER_DISABLED"]:
            with self.subTest(line=line):self.check_log(line,True)
    def test_plugin_errors_are_not_masked_by_console_success(self):
        for line in ["ND_PAPER_CONFIG_REJECTED: IOException","ND_PAPER_NEEDS_SHUTDOWN_FAILED","ND_PAPER_LEDGER_HALTED",
                     "Could not pass event PlayerJoinEvent to NeonDistrict v0.2.0",
                     "Task #42 for NeonDistrict v0.2.0 generated an exception","Clock flush failed",
                     "Error occurred while disabling NeonDistrict v0.2.0"]:
            with self.subTest(line=line):self.check_log(line,False)
if __name__=="__main__":unittest.main()
