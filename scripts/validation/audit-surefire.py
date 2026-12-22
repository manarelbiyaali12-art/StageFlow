#!/usr/bin/env python3
"""Summarize actual Surefire XML. No XML = not verified; do not infer failures by name."""
import argparse
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET


def summarize(folder):
    files = sorted(folder.glob('TEST-*.xml'))
    if not files: raise ValueError('No Surefire TEST-*.xml files')
    total = dict(tests=0, failures=0, errors=0, skipped=0)
    failed = []
    for path in files:
        suite = ET.parse(path).getroot()
        if suite.tag != 'testsuite': raise ValueError('Invalid Surefire suite')
        for key in total:
            count = int(suite.attrib.get(key, '0'))
            if count < 0: raise ValueError('Invalid count')
            total[key] += count
        for case in suite.findall('testcase'):
            for kind in ('failure','error'):
                if case.find(kind) is not None:
                    # Keep only names, not stacktrace or secrets; inspect the private XML on your workstation.
                    failed.append(dict(classname=case.get('classname',''), name=case.get('name',''), kind=kind))
    if len(failed) != total['failures'] + total['errors']: raise ValueError('Failure counts do not reconcile')
    if total['tests'] <= total['skipped'] or sum(total[k] for k in ('failures','errors','skipped')) > total['tests']:
        raise ValueError('No executed tests or inconsistent totals')
    return dict(suites=len(files), **total, failed=failed)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('reports',type=Path)
    args=parser.parse_args()
    try: result=summarize(args.reports)
    except (ValueError,OSError,ET.ParseError):
        print('BLOCKED: missing or invalid Surefire reports',file=sys.stderr); return 2
    print(json.dumps(result,indent=2))
    return 1 if result['failures'] or result['errors'] else 0

if __name__=='__main__': sys.exit(main())
