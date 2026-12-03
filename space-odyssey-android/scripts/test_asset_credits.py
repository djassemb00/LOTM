"""Credit coverage only: does not verify upstream ownership or license grants."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]


def credit_errors(names, text):
    rows = re.findall(r'^\| `([^`]+\.glb)` \| (.+)$', text, re.MULTILINE)
    credited = [name for name, _ in rows]
    errors = []
    if set(names) != set(credited):
        errors.append('asset/credit filename mismatch')
    if len(credited) != len(set(credited)):
        errors.append('duplicate credit')
    for _, row in rows:
        cells = row.split('|')
        if len(cells) != 4 or not all(c.strip() for c in cells[:3]):
            errors.append('incomplete credit row')
    return errors


class AssetCreditTest(unittest.TestCase):
    def test_shipped_models_have_unique_credit_rows(self):
        folder = ROOT / 'app/src/main/assets/models'
        self.assertEqual([], credit_errors({p.name for p in folder.glob('*.glb')}, (folder / 'CREDITS.md').read_text()))

    def test_missing_credit_is_rejected(self):
        self.assertTrue(credit_errors({'new.glb'}, ''))

    def test_duplicate_credit_is_rejected(self):
        row = '| `a.glb` | Model | Author | License |\n'
        self.assertTrue(credit_errors({'a.glb'}, row * 2))

    def test_stale_credit_is_rejected(self):
        self.assertTrue(credit_errors(set(), '| `old.glb` | Model | Author | License |\n'))
