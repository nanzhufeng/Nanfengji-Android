#!/usr/bin/env python3
"""Read-only coverage, live authority routing, owner-source and known stale-text checks.

This validates declared structure and explicit counterexamples, never natural-language
semantics, runtime behavior, external services, or installation authorization.
"""
import argparse
import json
import re
from pathlib import Path


def inspect(root, data):
    rows = data['documents']
    errors = []
    files = {str(p.relative_to(root)) for pattern in data['scope']
             for p in root.glob(pattern) if p.is_file()}
    declared = [row['path'] for row in rows]
    if len(declared) != len(set(declared)):
        errors.append('duplicate document registration')
    errors += ['unregistered: ' + p for p in sorted(files - set(declared))]
    errors += ['missing registered document: ' + p for p in sorted(set(declared) - files)]
    by_path = {row['path']: row for row in rows}
    owners = set(data['owners'].values())
    for domain, path in data['owners'].items():
        if path not in by_path or by_path[path]['role'] not in ('contract', 'rule'):
            errors.append('invalid authority: ' + domain + ' -> ' + path)
    content_by_path = {}
    for row in rows:
        relative = row['path']
        path = (root / relative).resolve()
        authority = (root / row['authority']).resolve()
        if not path.is_relative_to(root) or not path.is_file():
            errors.append('invalid document path: ' + relative)
            continue
        if row['role'] not in data['roles']:
            errors.append('invalid role: ' + relative)
        content = path.read_text(encoding='utf-8')
        content_by_path[relative] = content
        markers = re.findall(r'<!-- nanfengji-contract-role: ([a-z-]+) -->', content)
        if markers != [row['role']]:
            errors.append('missing or ambiguous role marker: ' + relative)
        if not authority.is_relative_to(root) or not authority.is_file():
            errors.append('missing authority route: ' + relative)
        if '[合同索引](' not in content:
            errors.append('missing contract index route: ' + relative)
        if row['role'] in ('contract', 'rule'):
            if relative not in owners:
                errors.append('unowned live contract: ' + relative)
            if row['authority'] != relative:
                errors.append('owner must route to itself: ' + relative)
        # Every declared route must resolve to a live owner or index. Existence alone
        # must not allow obsolete evidence or a reference cycle to become authority.
        current = row['authority']
        visited = set()
        while True:
            target = by_path.get(current)
            if target is None:
                errors.append('unregistered authority route: ' + relative + ' -> ' + current)
                break
            if target['role'] == 'history':
                errors.append('historical authority route: ' + relative + ' -> ' + current)
                break
            if target['role'] in ('contract', 'rule', 'index'):
                break
            if current in visited:
                errors.append('authority route cycle: ' + relative)
                break
            visited.add(current)
            current = target['authority']
        successor = row.get('superseded_by')
        if successor is not None:
            if row['role'] != 'history' or successor not in by_path or by_path[successor]['role'] == 'history':
                errors.append('invalid superseded route: ' + relative)
    bindings = data.get('source_bindings', {})
    for domain, paths in bindings.items():
        if domain not in data['owners'] or not paths:
            errors.append('invalid owner source binding: ' + domain)
        for relative in paths:
            source = (root / relative).resolve()
            if not source.is_relative_to(root) or not source.is_file():
                errors.append('missing owning source: ' + domain + ' -> ' + relative)
    if bindings:
        for domain in sorted(set(data['owners']) - set(bindings)):
            errors.append('owner without source binding: ' + domain)
    for guard in data.get('live_text_guards', []):
        relative = guard['path']
        row = by_path.get(relative)
        if row is None:
            errors.append('text guard targets unregistered document: ' + relative)
        elif row['role'] != 'history':
            for phrase in guard['forbidden']:
                if phrase in content_by_path.get(relative, ''):
                    errors.append('known stale wording: ' + relative + ': ' + phrase)
    audit = data.get('latest_semantic_audit')
    if audit is not None and (audit not in by_path or by_path[audit]['role'] != 'history'):
        errors.append('latest semantic audit must be registered history')
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--project-root', type=Path, required=True)
    args = parser.parse_args()
    root = args.project_root.resolve()
    data = json.loads((root / 'docs/contracts/registry.json').read_text(encoding='utf-8'))
    errors = inspect(root, data)
    print(json.dumps({'registered_documents': len(data['documents']),
                      'domains': len(data['owners']),
                      'source_bindings_checked': sum(map(len, data.get('source_bindings', {}).values())),
                      'latest_semantic_audit': data.get('latest_semantic_audit'),
                      'errors': errors}, ensure_ascii=False, indent=2))
    return int(bool(errors))


if __name__ == '__main__':
    raise SystemExit(main())
