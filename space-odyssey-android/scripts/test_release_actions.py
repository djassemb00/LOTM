import json
import unittest
from inventory_release_actions import OUTPUT, body_end, extract_actions, inventory


class ReleaseActionInventoryTest(unittest.TestCase):
    def test_baseline_has_no_drift(self):
        self.assertEqual(json.loads(OUTPUT.read_text()), inventory())

    def test_nested_lambda_and_quoted_braces_are_preserved(self):
        text = ' act("ع", "Example") { engine.importJsonBackup("{\\"schema\\":20}"); if (true) { engine.other() } }'
        actions = extract_actions(text)
        self.assertEqual(['importJsonBackup', 'other'], actions[0]['engine_calls'])
        self.assertIn('schema', actions[0]['callback_source'])

    def test_unsupported_dynamic_label_fails_instead_of_omission(self):
        with self.assertRaises(ValueError):
            extract_actions(' act(dynamicAr, "Example") { engine.other() }')

    def test_unclosed_body_fails(self):
        with self.assertRaises(ValueError):
            body_end('engine.other() {', 0)

    def test_actions_are_not_marked_accepted(self):
        data = inventory()
        for family in data['families']:
            self.assertTrue(family['actions'])
            for action in family['actions']:
                self.assertEqual('unreviewed', action['acceptance'])
                self.assertTrue(action['ar'])
                self.assertTrue(action['en'])


if __name__ == '__main__':
    unittest.main()
