#!/usr/bin/env python3
"""Summarize actual Gradle JUnit XML, never declared suite sizes or code coverage."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET


def summarize(folder):
    files = sorted(Path(folder).glob('TEST-*.xml'))
    if not files:
        raise ValueError('No JUnit XML reports found')
    totals = dict(tests=0, failures=0, errors=0, skipped=0)
    for path in files:
        root = ET.parse(path).getroot()
        if root.tag != 'testsuite':
            raise ValueError('Expected Gradle testsuite XML')
        cases = root.findall('testcase')
        observed = dict(tests=len(cases),
                        failures=sum(c.find('failure') is not None for c in cases),
                        errors=sum(c.find('error') is not None for c in cases),
                        skipped=sum(c.find('skipped') is not None for c in cases))
        if any(int(root.get(key, '0')) != count for key, count in observed.items()):
            raise ValueError('JUnit counters do not match testcase records')
        for key, count in observed.items():
            totals[key] += count
    totals['executed'] = totals['tests'] - totals['skipped']
    totals['reports'] = len(files)
    if totals['executed'] <= 0:
        raise ValueError('No executed test cases (empty or all skipped)')
    return totals


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder')
    parser.add_argument('--label', default='JVM tests')
    parser.add_argument('--summary', type=Path)
    args = parser.parse_args()
    try:
        result = summarize(args.folder)
    except (ValueError, ET.ParseError, OSError) as error:
        print(f'JUnit evidence unavailable/invalid: {error}')
        return 1
    line = (f"{args.label}: {result['executed']} executed / {result['tests']} cases; "
            f"{result['failures']} failures, {result['errors']} errors, {result['skipped']} skipped "
            f"in {result['reports']} reports. Not code coverage or device-test evidence.")
    print(line)
    if args.summary:
        with args.summary.open('a') as stream:
            stream.write(line + '\n\n')
    return int(bool(result['failures'] or result['errors']))


if __name__ == '__main__':
    raise SystemExit(main())
