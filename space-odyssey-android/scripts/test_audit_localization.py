import unittest
from audit_localization import audit


class LocalizationAuditTest(unittest.TestCase):
    def test_valid_literal_pair(self):
        self.assertEqual((1, []), audit('text(lang, "مرحبا", "Hello")'))

    def test_arabic_in_english_fails(self):
        count, errors = audit('text(lang, "مرحبا", "Hello مرحبا")')
        self.assertEqual(1, count)
        self.assertTrue(errors)

    def test_blank_translation_fails(self):
        self.assertTrue(audit('text(lang, "مرحبا", "  ")')[1])

    def test_native_switch_name_is_narrow_exception(self):
        source = 'fun toggleLang(lang: Language) = text(lang, "اللغة", "Language: English ⇄ العربية")'
        self.assertEqual((1, []), audit(source))
        self.assertTrue(audit(source.replace('toggleLang', 'other'))[1])

    def test_dynamic_expressions_are_not_counted(self):
        self.assertEqual((0, []), audit('text(lang, arabicValue, englishValue)'))


if __name__ == '__main__':
    unittest.main()
