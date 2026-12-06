import unittest
from qa_budget import count_runs, LIMITS


class BudgetTests(unittest.TestCase):
    def test_counts_distinct_marked_runs_even_failed(self):
        runs = [{'id': 1, 'display_title': 'ND QA baseline', 'conclusion': 'failure'}, {'id': 1, 'display_title': 'ND QA baseline'}, {'id': 2, 'display_title': 'ND QA headless', 'conclusion': 'cancelled'}, {'id': 3, 'display_title': 'ND QA none'}, {'id': 4, 'display_title': 'ND QA core'}, {'id': 5, 'display_title': 'ND QA baseline'}]
        self.assertEqual(dict(count_runs(runs, 5)), {'baseline': 1, 'headless': 1, 'core': 1})

    def test_unmarked_runs_do_not_count(self):
        self.assertEqual(count_runs([{'id': 1, 'display_title': 'ordinary commit'}], 2), {})

    def test_caps_leave_reserve(self):
        caps = {'core': 5, 'baseline': 15, 'headless': 30}
        self.assertEqual(sum(LIMITS[k] * caps[k] for k in caps), 1300)


if __name__ == '__main__':
    unittest.main()
