#!/usr/bin/env python3
"""Inventory static act(ar,en){...} declarations in UI14/UI15; not all UI controls."""
import argparse
import json
import re
from pathlib import Path
from inventory_release_surface import ROOT, DIALOGS

OUTPUT = ROOT / 'release_action_inventory.json'
LABEL = r'"(?:\\.|[^"\\])*"'
CALL = re.compile(r'^\s*act\(\s*(' + LABEL + r')\s*,\s*(' + LABEL + r')\s*\)\s*\{', re.M)


def body_end(text, start):
    """Find closing brace, ignoring strings/comments (limited Kotlin source scanner)."""
    depth, i = 1, start
    while i < len(text):
        if text.startswith('//', i):
            newline = text.find('\n', i)
            i = len(text) if newline < 0 else newline + 1
            continue
        if text.startswith('/*', i):
            end = text.find('*/', i + 2)
            if end < 0:
                raise ValueError('Unclosed comment')
            i = end + 2
            continue
        if text[i] in ('"', "'"):
            quote = text[i]
            i += 1
            while i < len(text):
                if text[i] == '\\':
                    i += 2
                elif text[i] == quote:
                    i += 1
                    break
                else:
                    i += 1
            continue
        if text[i] == '{':
            depth += 1
        elif text[i] == '}':
            depth -= 1
            if depth == 0:
                return i
        i += 1
    raise ValueError('Unclosed action body')


def extract_actions(text):
    matches = list(CALL.finditer(text))
    if len(matches) != len(re.findall(r'^\s*act\(', text, re.M)):
        raise ValueError('Unsupported act declaration; review scanner instead of silently omitting it')
    actions = []
    for index, match in enumerate(matches, 1):
        body = text[match.end():body_end(text, match.end())]
        actions.append({'ordinal': index, 'ar': json.loads(match[1]), 'en': json.loads(match[2]),
                        'engine_calls': sorted(set(re.findall(r'\bengine\.(\w+)\(', body))),
                        'callback_source': body.strip(), 'acceptance': 'unreviewed'})
    return actions


def inventory():
    text = (ROOT / DIALOGS).read_text()
    families = []
    for feature_id, function in [('UI14', 'showNetworkDialog'), ('UI15', 'showPerformanceDialog')]:
        start = re.search(r'^    fun ' + function + r'\(', text, re.M)
        if not start:
            raise ValueError('Missing ' + function)
        rest = text[start.end():]
        next_function = re.search(r'^    (?:private |internal |public )?fun ', rest, re.M)
        chunk = rest[:next_function.start()] if next_function else rest
        families.append({'id': feature_id, 'function': function, 'actions': extract_actions(chunk)})
    return {'schema': 1, 'kind': 'static-action-source-heuristic-not-acceptance',
            'source': DIALOGS, 'families': families,
            'exclusions': ['Dynamic makeButton loops including graphics quality/FPS are NOT enumerated.',
                           'No runtime visibility, release gating or feature completeness is inferred.',
                           'Callback source can contain fixed sample inputs; inspect semantic outcomes manually.']}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    text = json.dumps(inventory(), ensure_ascii=False, indent=2) + '\n'
    if args.check:
        if not OUTPUT.exists() or OUTPUT.read_text() != text:
            raise SystemExit('Release action baseline drift: regenerate and review')
        print('Static UI14/UI15 action baseline matches; NOT runtime acceptance.')
    else:
        OUTPUT.write_text(text)


if __name__ == '__main__':
    main()
