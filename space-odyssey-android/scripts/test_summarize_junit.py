import tempfile
from pathlib import Path
import unittest
from summarize_junit import summarize


class JunitSummaryTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.folder = Path(self.temp.name)

    def report(self, body, tests=1, failures=0, errors=0, skipped=0):
        (self.folder / 'TEST-example.xml').write_text(
            f'<testsuite tests="{tests}" failures="{failures}" errors="{errors}" skipped="{skipped}">{body}</testsuite>')

    def test_actual_testcases_not_hardcoded_suite_size(self):
        self.report('<testcase name="a"/><testcase name="b"><skipped/></testcase>', tests=2, skipped=1)
        result = summarize(self.folder)
        self.assertEqual(1, result['executed'])
        self.assertEqual(1, result['skipped'])

    def test_failures_and_errors_remain_visible(self):
        self.report('<testcase><failure/></testcase><testcase><error/></testcase>', tests=2, failures=1, errors=1)
        result = summarize(self.folder)
        self.assertEqual(1, result['failures'])
        self.assertEqual(1, result['errors'])

    def test_missing_empty_and_all_skipped_are_not_success(self):
        with self.assertRaises(ValueError):
            summarize(self.folder)
        self.report('', tests=0)
        with self.assertRaises(ValueError):
            summarize(self.folder)
        self.report('<testcase><skipped/></testcase>', skipped=1)
        with self.assertRaises(ValueError):
            summarize(self.folder)

    def test_inconsistent_counters_are_rejected(self):
        self.report('<testcase/>', tests=42)
        with self.assertRaises(ValueError):
            summarize(self.folder)

    def test_multiple_reports_are_aggregated(self):
        self.report('<testcase/>')
        (self.folder / 'TEST-second.xml').write_text('<testsuite tests="1"><testcase/></testsuite>')
        self.assertEqual(2, summarize(self.folder)['executed'])
