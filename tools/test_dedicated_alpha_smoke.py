import contextlib
import io
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from dedicated_alpha_smoke import CLOSED, Console, smoke


class FakeConsole:
    """Protocol fixture only; never counts as a real server boot."""
    boots = 0
    instances = []
    changed = False

    def __init__(self, directory, logfile):
        type(self).boots += 1
        self.boot = type(self).boots
        self.directory = directory
        self.commands = []
        self.closed = False
        self.stopped = False
        type(self).instances.append(self)

    def expect(self, pattern, timeout):
        if "ND_ALPHA_TICKETS_" in pattern.pattern:
            return pattern.search("ND_ALPHA_TICKETS_PASS forcedChunks=0")
        return None

    def send(self, command):
        self.commands.append(command)

    def wait_chunks(self):
        self.commands.append("chunks")

    def barrier(self, label, timeout=90):
        self.commands.append("barrier:" + label)

    def snapshot(self):
        return ("8,4,10,100,200,0,3,1,100", "changed" if self.changed and self.boot == 2 else "original")

    def stop(self):
        self.stopped = True
        (self.directory / "world").mkdir(exist_ok=True)
        (self.directory / "world/level.dat").write_bytes(b"fixture")
        for rel in ("data/cyberspace_workshop_experiment.dat", "data/cyberspace_factions_experiment.dat", "entities/r.0.0.mca"):
            p = self.directory / "world" / rel
            p.parent.mkdir(exist_ok=True)
            p.write_bytes(b"fixture")

    def close(self):
        self.closed = True


class DedicatedAlphaSmokeTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.server = self.root / "server"
        self.server.mkdir()
        self.logs = self.root / "logs"
        self.props = self.server / "server.properties"
        self.props.write_text("server-ip=127.0.0.1\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\nlevel-name=world\n")
        (self.server / "eula.txt").write_text("eula=true\n")
        (self.server / "run.sh").write_text("# fixture")
        FakeConsole.boots = 0
        FakeConsole.instances = []
        FakeConsole.changed = False

    def run_fixture(self):
        with patch("dedicated_alpha_smoke.Console", FakeConsole), contextlib.redirect_stdout(io.StringIO()) as output:
            smoke(self.server, self.logs)
            return output.getvalue()

    def test_two_boots_and_no_reconstruction(self):
        result = self.run_fixture()
        self.assertIn("ND_DEDICATED_RESTART_PASS", result)
        first, second = FakeConsole.instances
        self.assertTrue(first.closed and second.closed and first.stopped and second.stopped)
        self.assertEqual(sum("function cyberspace_map:" in c for c in first.commands), 4)
        self.assertFalse(any("function cyberspace_map:" in c for c in second.commands))
        self.assertTrue(any("district alpha_bind" in c for c in second.commands))
        self.assertIn("forcedChunks=0", result)
        self.assertLess(second.commands.index("forceload remove all"), second.commands.index("district alpha_verify_tickets"))
        self.assertNotIn("forceload remove all", first.commands)

    def test_changed_census_rejected(self):
        FakeConsole.changed = True
        with self.assertRaisesRegex(RuntimeError, "Population or opening stocks"):
            self.run_fixture()
        self.assertTrue(all(c.closed for c in FakeConsole.instances))

    def test_existing_world_rejected(self):
        (self.server / "world").mkdir()
        (self.server / "world/level.dat").write_bytes(b"keep")
        with self.assertRaisesRegex(ValueError, "unused world"):
            self.run_fixture()
        self.assertEqual(FakeConsole.boots, 0)

    def test_public_listener_rejected(self):
        self.props.write_text(self.props.read_text().replace("127.0.0.1", "0.0.0.0"))
        with self.assertRaisesRegex(ValueError, "loopback"):
            self.run_fixture()
        self.assertEqual(FakeConsole.boots, 0)

    def test_duplicate_auth_rejected(self):
        self.props.write_text(self.props.read_text() + "online-mode=true\n")
        with self.assertRaisesRegex(ValueError, "duplicate server property"):
            self.run_fixture()

    def test_restore_retries_only_pending_then_returns_exact_snapshot(self):
        from unittest.mock import Mock
        console = Console.__new__(Console)
        console.send = Mock()
        good = "ND_CLOSED_ALPHA_PASS modules=11 workers=9 factions=8 ticks=0 stocks="+",".join(["1"]*24)+" census=12345678-1234-1234-1234-123456789abc"
        console.expect = Mock(side_effect=[Mock(group=Mock(return_value="ND_CLOSED_ALPHA_PENDING: Habitantes")), Mock(group=Mock(return_value=good))])
        with patch("dedicated_alpha_smoke.time.sleep"), contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(console.snapshot(), CLOSED.fullmatch(good).groups())
        self.assertEqual(console.send.call_count, 2)

    def test_persistent_state_failure_is_not_retried(self):
        from unittest.mock import Mock
        console = Console.__new__(Console)
        console.send = Mock()
        console.expect = Mock(return_value=Mock(group=Mock(return_value="ND_CLOSED_ALPHA_FAIL: state installed=false")))
        with self.assertRaisesRegex(RuntimeError, "installed=false"):
            console.snapshot()
        self.assertEqual(console.send.call_count, 1)

    def test_real_console_lines_recognize_pending_and_failure(self):
        import queue
        from unittest.mock import Mock
        console = Console.__new__(Console)
        console.send = Mock()
        console.lines = queue.Queue()
        prefix = "[15:36:38] [Server thread/INFO] [minecraft/MinecraftServer]: "
        console.lines.put(prefix + "ND_CLOSED_ALPHA_PENDING: Habitantes")
        good = "ND_CLOSED_ALPHA_PASS modules=11 workers=9 factions=8 ticks=0 stocks=" + ",".join(["1"] * 24) + " census=12345678-1234-1234-1234-123456789abc"
        console.lines.put(prefix + good)
        with patch("dedicated_alpha_smoke.time.sleep"), contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(console.snapshot(timeout=1), CLOSED.fullmatch(good).groups())
        self.assertEqual(console.send.call_count, 2)
        console.lines.put(prefix + "ND_CLOSED_ALPHA_FAIL: S03/Q03 floor missing")
        with self.assertRaisesRegex(RuntimeError, "floor missing"):
            console.snapshot(timeout=1)

    def test_marker_requires_all_checks(self):
        good = "ND_CLOSED_ALPHA_PASS modules=11 workers=9 factions=8 ticks=0 stocks=8,4,10,100,200,0,3,1,100,8,2,1,8,4,0,6,3,2,0,0,2,1,0,2 census=12345678-1234-1234-1234-123456789abc"
        self.assertIsNotNone(CLOSED.search(good))
        self.assertIsNone(CLOSED.search(good.replace("ticks=0", "ticks=1")))
        self.assertIsNone(CLOSED.search(good.replace("workers=9", "workers=8")))


if __name__ == "__main__":
    unittest.main()
