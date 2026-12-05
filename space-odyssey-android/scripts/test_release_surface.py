import json
import unittest
from inventory_release_surface import ROOT, OUTPUT, inventory


class ReleaseSurfaceBaselineTest(unittest.TestCase):
    def test_generated_baseline_has_no_drift(self):
        self.assertEqual(json.loads(OUTPUT.read_text()), inventory())

    def test_activity_targets_have_public_dialog_declarations(self):
        data = inventory()
        public = {x['function'] for x in data['dialog_declarations'] if x['visibility'] == 'public'}
        self.assertTrue(data['activity_entries'])
        for entry in data['activity_entries']:
            self.assertTrue(entry['dialogs'], entry['callback'])
            self.assertTrue(set(entry['dialogs']) <= public, entry['callback'])
            self.assertEqual('unreviewed', entry['acceptance'])

    def test_chosen_scope_is_not_reduced_to_local_core(self):
        scope = inventory()['scope']
        self.assertEqual('limited-apk-test', scope['channel'])
        self.assertEqual('all-visible-features-supported', scope['feature_target'])
        self.assertEqual('general-not-child-directed', scope['audience'])
        self.assertIn('R01', (ROOT / 'RELEASE_SCOPE_AND_ACCEPTANCE.md').read_text())


if __name__ == '__main__':
    unittest.main()
