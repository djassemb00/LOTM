#!/usr/bin/env python3
"""Validate/describe JaCoCo evidence, not a minimum-coverage or regression gate."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET


def summarize(path):
    root = ET.parse(path).getroot()
    if root.tag != 'report':
        raise ValueError('Expected JaCoCo report root')
    classes = root.findall('./package/class')
    sources = root.findall('./package/sourcefile')
    if not classes or not sources:
        raise ValueError('Coverage has no classes/source files')
    counters = {}
    for node in root.findall('counter'):
        kind = node.get('type')
        if kind in counters:
            raise ValueError('Duplicate report counter')
        missed, covered = int(node.attrib['missed']), int(node.attrib['covered'])
        if missed < 0 or covered < 0:
            raise ValueError('Negative coverage counter')
        counters[kind] = (missed, covered)
    if 'LINE' not in counters or 'INSTRUCTION' not in counters:
        raise ValueError('Missing LINE/INSTRUCTION counters')
    for kind in ('LINE', 'INSTRUCTION'):
        missed, covered = counters[kind]
        if missed + covered == 0 or covered == 0:
            raise ValueError(f'No measured/executed {kind} coverage')
    missed, covered = counters['LINE']
    return dict(classes=len(classes), sources=len(sources), missed=missed,
                covered=covered, total=missed + covered, percent=100.0 * covered / (missed + covered))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('report', type=Path)
    parser.add_argument('--summary', type=Path)
    args = parser.parse_args()
    try:
        result = summarize(args.report)
    except (ValueError, KeyError, OSError, ET.ParseError) as error:
        print(f'Coverage evidence invalid: {error}')
        return 1
    text = (f"Debug JVM JaCoCo: {result['covered']}/{result['total']} lines covered "
            f"({result['percent']:.2f}%), {result['classes']} classes, {result['sources']} source files. "
            "Evidence check only; no baseline regression gate, device coverage or assertion-quality claim.")
    print(text)
    if args.summary:
        with args.summary.open('a') as stream:
            stream.write(text + '\n\n')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
