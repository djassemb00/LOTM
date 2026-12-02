import unittest
from audit_localization import audit, pairs_and_calls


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

    def test_comments_and_documentation_do_not_count_as_coverage(self):
        source = '// text(lang, "مرحبا", "Hello")\n/* outer /* nested */ text(lang, "x", "y") */'
        self.assertEqual((0, []), audit(source))
        self.assertEqual(0, pairs_and_calls(source)[1])

    def test_text_inside_quoted_examples_is_not_a_call(self):
        source = 'val example = """text(lang, "مرحبا", "Hello")"""'
        self.assertEqual((0, []), audit(source))

    def test_unicode_escape_arabic_and_escaped_whitespace_are_checked(self):
        self.assertTrue(audit(r'text(lang, "مرحبا", "\u0627")')[1])
        self.assertTrue(audit(r'text(lang, "مرحبا", "\n\t")')[1])

    def test_literal_backslash_u_is_not_mistaken_for_arabic(self):
        self.assertEqual((1, []), audit(r'text(lang, "مسار", "\\u0627")'))

    def test_templates_are_skipped_and_reported_in_call_count(self):
        source = 'text(lang, "أهلا $name", "Hello $name")'
        self.assertEqual((0, []), audit(source))
        self.assertEqual(1, pairs_and_calls(source)[1])
        self.assertEqual((1, []), audit(r'text(lang, "دولار", "Price \$name")'))


if __name__ == '__main__':
    unittest.main()
