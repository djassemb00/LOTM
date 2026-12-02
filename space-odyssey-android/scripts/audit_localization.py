#!/usr/bin/env python3
"""Check literal text(lang, ar, en) pairs only; not a Kotlin parser or linguistic review.

Dynamic expressions, other files and layout/terminology are explicitly outside coverage.
"""
import argparse
from pathlib import Path
import re

LITERAL = r'"(?:\\.|[^"\\])*"'
PAIR = re.compile(r'\btext\(\s*lang\s*,\s*(' + LITERAL + r')\s*,\s*(' + LITERAL + r')\s*\)', re.S)
ARABIC = re.compile(r'[\u0621-\u063a\u0641-\u064a\u066e-\u06d3\u06fa-\u06fc]')


def audit(source):
    pairs = list(PAIR.finditer(source))
    errors = []
    for match in pairs:
        ar, en = match.groups()
        line = source.count('\n', 0, match.start()) + 1
        if not ar[1:-1].strip() or not en[1:-1].strip():
            errors.append(f'line {line}: empty literal translation')
        # Intentional native-language name in the language switcher only.
        native_language_switch = 'fun toggleLang(' in source[source.rfind('\n', 0, match.start()) + 1:match.start()]
        if ARABIC.search(en) and not (native_language_switch and en == '"Language: English ⇄ العربية"'):
            errors.append(f'line {line}: Arabic letters in English literal')
    return len(pairs), errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('path', nargs='?', type=Path,
                        default=Path(__file__).resolve().parents[1] / 'app/src/main/java/com/lotm/spaceodyssey/game/Localization.kt')
    args = parser.parse_args()
    count, errors = audit(args.path.read_text(encoding='utf-8'))
    print(f'{count} literal bilingual pairs inspected in {args.path.name}; dynamic expressions and other files NOT checked.')
    if count == 0:
        errors.append('No literal pairs found; refusing an empty audit.')
    for error in errors:
        print(error)
    raise SystemExit(1 if errors else 0)


if __name__ == '__main__':
    main()
