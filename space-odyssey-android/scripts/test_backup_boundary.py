"""Source backup allowlist contract, not Android restore/deletion verification."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1] / 'app/src/main'
A = '{http://schemas.android.com/apk/res/android}'
ALLOWED = {('sharedpref', 'space_odyssey_save_v2.xml'), ('sharedpref', 'space_odyssey_slots_v1.xml')}


def valid_scope(scope):
    children = list(scope)
    return (len(children) == 2 and all(e.tag == 'include' for e in children)
            and {(e.get('domain'), e.get('path')) for e in children} == ALLOWED)


class BackupBoundaryTest(unittest.TestCase):
    def test_manifest_points_to_reviewed_rules(self):
        app = ET.parse(ROOT / 'AndroidManifest.xml').getroot().find('application')
        self.assertEqual('true', app.get(A + 'allowBackup'))
        self.assertEqual('@xml/backup_rules', app.get(A + 'fullBackupContent'))
        self.assertEqual('@xml/data_extraction_rules', app.get(A + 'dataExtractionRules'))

    def test_legacy_and_both_modern_scopes_are_include_only(self):
        legacy = ET.parse(ROOT / 'res/xml/backup_rules.xml').getroot()
        self.assertEqual('full-backup-content', legacy.tag)
        self.assertTrue(valid_scope(legacy))
        modern = ET.parse(ROOT / 'res/xml/data_extraction_rules.xml').getroot()
        self.assertEqual('data-extraction-rules', modern.tag)
        self.assertEqual(['cloud-backup', 'device-transfer'], [e.tag for e in modern])
        for scope in modern:
            self.assertTrue(valid_scope(scope))

    def test_privacy_inclusion_and_parent_exclusion_are_rejected(self):
        base = '<scope><include domain="sharedpref" path="space_odyssey_save_v2.xml"/><include domain="sharedpref" path="space_odyssey_slots_v1.xml"/>{}</scope>'
        for addition in ('<include domain="sharedpref" path="lotm_privacy.xml"/>',
                         '<include domain="sharedpref" path="lotm_crash.xml"/>',
                         '<include domain="sharedpref" path="."/>',
                         '<exclude domain="sharedpref" path="."/>'):
            self.assertFalse(valid_scope(ET.fromstring(base.format(addition))))
