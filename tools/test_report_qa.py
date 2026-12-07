import unittest
from report_qa import select, redact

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

    def test_bounds(self):
        self.assertLessEqual(len(select(['error ' + str(i) for i in range(500)])), 90)
        self.assertLessEqual(len(select(['error ' + 'x'*5000])[0]), 1600)
