#!/usr/bin/env python3
"""Read-only contract coverage, authority, role and known stale-phrase checks."""
import argparse
import json
import re
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--project-root', type=Path, required=True)
    args = parser.parse_args()
    root = args.project_root.resolve()
    data = json.loads((root / 'docs/contracts/registry.json').read_text())
    rows = data['documents']
    errors = []
    files = {str(p.relative_to(root)) for pattern in data['scope'] for p in root.glob(pattern) if p.is_file()}
    declared = [row['path'] for row in rows]
    if len(declared) != len(set(declared)):
        errors.append('duplicate document registration')
    for path in sorted(files - set(declared)):
        errors.append('unregistered: ' + path)
    for path in sorted(set(declared) - files):
        errors.append('missing registered document: ' + path)
    by_path = {row['path']: row for row in rows}
    for domain, path in data['owners'].items():
        if path not in by_path or by_path[path]['role'] not in ('contract', 'rule'):
            errors.append('invalid authority: ' + domain + ' -> ' + path)
    for row in rows:
        path = (root / row['path']).resolve()
        authority = (root / row['authority']).resolve()
        if not path.is_relative_to(root) or not path.is_file():
            errors.append('invalid document path: ' + row['path'])
            continue
        if row['role'] not in data['roles']:
            errors.append('invalid role: ' + row['path'])
        content = path.read_text()
        markers = re.findall(r'<!-- nanfengji-contract-role: ([a-z-]+) -->', content)
        if markers != [row['role']]:
            errors.append('missing or ambiguous role marker: ' + row['path'])
        if not authority.is_relative_to(root) or not authority.is_file():
            errors.append('missing authority route: ' + row['path'])
        if '[合同索引](' not in content:
            errors.append('missing contract index route: ' + row['path'])
    # Explicit regressions observed in this project; not a natural-language proof.
    stale = {
        'docs/product-brief.md': ['当前 P0 不取图、不入账'],
        'docs/context.md': ['→ 多区域、多来源 OCR 字段证据'],
        'docs/user-preference-rules.md': ['可自动删除'],
        'docs/architecture-governance.md': ['凭据来源迁移尚未实现', '现有实现仍读取被忽略的', '设置主页只展示千问'],
    }
    for relative, phrases in stale.items():
        file = root / relative
        if file.is_file():
            content = file.read_text()
            for phrase in phrases:
                if phrase in content:
                    errors.append('known stale wording: ' + relative + ': ' + phrase)
    print(json.dumps({'registered_documents': len(rows), 'domains': len(data['owners']),
                      'errors': errors}, ensure_ascii=False, indent=2))
    return int(bool(errors))


if __name__ == '__main__':
    raise SystemExit(main())
