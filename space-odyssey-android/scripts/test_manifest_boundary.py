"""Source-manifest contract, not a merged-manifest/device security certification."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

A = '{http://schemas.android.com/apk/res/android}'
ROOT = Path(__file__).resolve().parents[1]


def violations(xml):
    root = ET.fromstring(xml)
    errors = []
    app = root.find('application')
    permissions = {p.get(A + 'name') for p in root.findall('uses-permission')}
    if permissions != {'android.permission.ACCESS_NETWORK_STATE', 'android.permission.VIBRATE'}:
        errors.append('permission surface changed')
    components = [c for c in app if c.tag in ('activity', 'activity-alias', 'service', 'receiver', 'provider')]
    if len(components) != 1:
        errors.append('component surface changed')
    for c in components:
        if c.tag != 'activity' or c.get(A + 'name') != '.MainActivity' or c.get(A + 'exported') != 'true':
            errors.append('unexpected entry point')
        filters = c.findall('intent-filter')
        if len(filters) != 1 or [(e.tag, e.get(A + 'name')) for e in filters[0]] != [
            ('action', 'android.intent.action.MAIN'), ('category', 'android.intent.category.LAUNCHER')]:
            errors.append('launcher-only filter changed')
    return errors


class ManifestBoundaryTest(unittest.TestCase):
    def setUp(self):
        self.xml = (ROOT / 'app/src/main/AndroidManifest.xml').read_text()

    def test_current_launcher_only_contract(self):
        self.assertEqual([], violations(self.xml))

    def test_network_permission_requires_review(self):
        self.assertTrue(violations(self.xml.replace('<application', '<uses-permission android:name="android.permission.INTERNET"/><application', 1)))

    def test_deep_link_requires_review(self):
        self.assertTrue(violations(self.xml.replace('</intent-filter>', '<data android:scheme="lotm"/></intent-filter>')))

    def test_additional_exported_component_requires_review(self):
        self.assertTrue(violations(self.xml.replace('</application>', '<provider android:name=".External" android:exported="true"/></application>')))
