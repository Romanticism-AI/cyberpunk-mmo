import unittest
from report_qa import select, redact, endurance_telemetry

class ReportTests(unittest.TestCase):
    def test_preserves_root_cause_before_stack(self):
        lines = ['start', 'GameTest failed: invalid transaction'] + ['    at gradle.Stack.frame'] * 300 + ['BUILD FAILED']
        out = select(lines)
        self.assertIn('GameTest failed: invalid transaction', out)
        self.assertIn('BUILD FAILED', out)
        self.assertLessEqual(len(out), 90)

    def test_redaction(self):
        self.assertEqual(redact('user@example.com /home/person/project'), '[email] [home]/project')
        self.assertNotIn('ghp_' + 'a'*40, redact('ghp_' + 'a'*40))

    def test_closed_alpha_markers_not_lost_in_noise(self):
        lines = ["startup"] + ["ordinary tick"] * 100
        marker = "ND_CLOSED_ALPHA_FAIL: S03/Q03 floor missing"
        lines += [marker] + ["ordinary tick"] * 100
        self.assertIn(marker, select(lines))

    def test_bounds(self):
        self.assertLessEqual(len(select(['error ' + str(i) for i in range(500)])), 90)
        self.assertLessEqual(len(select(['error ' + 'x'*5000])[0]), 1600)

    def test_endurance_numeric_allowlist_and_deduplication(self):
        day = 'ND_ENDURANCE_DAY day=1 ticks=48000 food=4 protein=2 substrate=3 served=8 resident=7 missedCurrent=2 missedPrevious=0 water=6 merchant=400 workshop=64 incidents=2 gardenStock=0 gardenCargo=2 foodFunds=45 rawDepot=6 rawCargo=0 cultureHarvests=2'
        npc = 'ND_ENDURANCE_NPC role=IVO samples=3600 home=900 panic=20 blocked=0 longestBlockedTicks=0'
        self.assertEqual(endurance_telemetry(['INFO ' + day, day, npc, npc + ' unwanted text', npc.replace('IVO', 'invalid')]), [day, npc])
        self.assertLessEqual(len(endurance_telemetry([npc.replace('samples=3600', 'samples=' + str(i)) for i in range(50)])), 12)
