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


def code_mask(source):
    """Keep code offsets, masking comments and quoted strings; not Kotlin interpolation parsing."""
    out = list(source)
    i = 0
    while i < len(source):
        start = i
        if source.startswith('//', i):
            end = source.find('\n', i)
            i = len(source) if end < 0 else end
        elif source.startswith('/*', i):
            depth = 1
            i += 2
            while i < len(source) and depth:
                if source.startswith('/*', i):
                    depth += 1
                    i += 2
                elif source.startswith('*/', i):
                    depth -= 1
                    i += 2
                else:
                    i += 1
        elif source.startswith('"""', i):
            end = source.find('"""', i + 3)
            i = len(source) if end < 0 else end + 3
        elif source[i] in ('"', "'"):
            quote = source[i]
            i += 1
            while i < len(source):
                if source[i] == '\\':
                    i += 2
                elif source[i] == quote:
                    i += 1
                    break
                else:
                    i += 1
        else:
            i += 1
            continue
        for j in range(start, min(i, len(source))):
            if out[j] != '\n':
                out[j] = ' '
    return ''.join(out)


def literal_value(token):
    # Sequentially decode Kotlin escapes; a literal backslash-u is not a Unicode escape.
    value = token[1:-1]
    out = []
    i = 0
    escapes = {'n': '\n', 'r': '\r', 't': '\t', 'b': '\b', '"': '"', "'": "'", '\\': '\\', '$': '$'}
    while i < len(value):
        if value[i] != '\\' or i + 1 >= len(value):
            out.append(value[i])
            i += 1
        elif value[i + 1] == 'u' and re.fullmatch(r'[0-9a-fA-F]{4}', value[i + 2:i + 6]):
            out.append(chr(int(value[i + 2:i + 6], 16)))
            i += 6
        else:
            out.append(escapes.get(value[i + 1], value[i + 1]))
            i += 2
    return ''.join(out)


def has_template(token):
    i = 1
    while i < len(token) - 1:
        if token[i] == '\\':
            i += 2
            continue
        if token[i] == '$' and (token[i + 1] == '{' or token[i + 1].isalpha() or token[i + 1] == '_'):
            return True
        i += 1
    return False


def pairs_and_calls(source):
    mask = code_mask(source)
    calls = [m for m in re.finditer(r'\btext\s*\(', mask)
             if not re.search(r'\bfun\s*$', mask[:m.start()])]
    pairs = [pair for call in calls if (pair := PAIR.match(source, call.start()))
             and not any(has_template(token) for token in pair.groups())]
    return pairs, len(calls)


def audit(source):
    pairs, _ = pairs_and_calls(source)
    errors = []
    for match in pairs:
        ar, en = match.groups()
        ar_value, en_value = literal_value(ar), literal_value(en)
        line = source.count('\n', 0, match.start()) + 1
        if not ar_value.strip() or not en_value.strip():
            errors.append(f'line {line}: empty literal translation')
        # Intentional native-language name in the language switcher only.
        native_language_switch = 'fun toggleLang(' in source[source.rfind('\n', 0, match.start()) + 1:match.start()]
        if ARABIC.search(en_value) and not (native_language_switch and en_value == 'Language: English ⇄ العربية'):
            errors.append(f'line {line}: Arabic letters in English literal')
    return len(pairs), errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('path', nargs='?', type=Path,
                        default=Path(__file__).resolve().parents[1] / 'app/src/main/java/com/lotm/spaceodyssey/game/Localization.kt')
    args = parser.parse_args()
    source = args.path.read_text(encoding='utf-8')
    count, errors = audit(source)
    _, calls = pairs_and_calls(source)
    print(f'{count} literal bilingual pairs inspected in {args.path.name}; dynamic expressions and other files NOT checked.')
    print(f'{calls} source text calls found; {calls - count} skipped (dynamic or unsupported syntax).')
    if count == 0:
        errors.append('No literal pairs found; refusing an empty audit.')
    for error in errors:
        print(error)
    raise SystemExit(1 if errors else 0)


if __name__ == '__main__':
    main()
