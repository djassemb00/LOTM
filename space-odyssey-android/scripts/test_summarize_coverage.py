from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET
from summarize_coverage import summarize


class CoverageSummaryTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.path = Path(folder.name) / 'coverage.xml'
        self.xml = ('<report name="test"><package name="example"><class name="Example"/>'
                    '<sourcefile name="Example.kt"/></package>'
                    '<counter type="LINE" missed="75" covered="25"/>'
                    '<counter type="INSTRUCTION" missed="90" covered="10"/></report>')

    def parse(self, text):
        self.path.write_text(text)
        return summarize(self.path)

    def test_reports_actual_ratio_without_arbitrary_threshold(self):
        result = self.parse(self.xml)
        self.assertEqual(25, result['covered'])
        self.assertEqual(100, result['total'])
        self.assertEqual(25.0, result['percent'])
        self.assertEqual(1, result['classes'])

    def test_nonempty_xml_is_not_sufficient(self):
        for xml in ('<report/>', '<notjacoco/>', self.xml.replace('<class name="Example"/>', '')):
            with self.assertRaises(ValueError):
                self.parse(xml)

    def test_zero_execution_and_zero_denominator_are_rejected(self):
        for xml in (self.xml.replace('covered="25"', 'covered="0"'),
                    self.xml.replace('missed="75" covered="25"', 'missed="0" covered="0"'),
                    self.xml.replace('covered="10"', 'covered="0"')):
            with self.assertRaises(ValueError):
                self.parse(xml)

    def test_negative_missing_or_duplicate_counters_are_rejected(self):
        for xml in (self.xml.replace('missed="75"', 'missed="-1"'),
                    self.xml.replace('type="LINE"', 'type="UNKNOWN"'),
                    self.xml.replace('</report>', '<counter type="LINE" missed="0" covered="1"/></report>')):
            with self.assertRaises(ValueError):
                self.parse(xml)

    def test_malformed_and_missing_files_fail(self):
        with self.assertRaises(OSError):
            summarize(self.path)
        with self.assertRaises(ET.ParseError):
            self.parse('<report')
