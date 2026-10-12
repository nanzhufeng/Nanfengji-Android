#!/usr/bin/env python3
"""Read-only local Markdown link and explicit source-input baseline validation."""
import argparse
import hashlib
import json
import re
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--project-root', type=Path, required=True)
    parser.add_argument('--baseline', type=Path, help='JSON path-to-SHA256 source-input manifest')
    parser.add_argument('files', type=Path, nargs='+', help='Markdown files relative to project root')
    args = parser.parse_args()
    root = args.project_root.resolve()
    missing = []
    checked = 0
    for relative in args.files:
        file = (root / relative).resolve()
        if not file.is_relative_to(root) or not file.is_file():
            missing.append({'file': str(relative), 'reason': 'missing or outside project'})
            continue
        content = file.read_text(encoding='utf-8')
        for match in re.finditer(r'\[[^\]]*\]\(([^)]+)\)', content):
            target = match.group(1).strip().strip('<>')
            if re.match(r'^[A-Za-z][A-Za-z0-9+.-]*:', target) or target.startswith('#'):
                continue
            checked += 1
            local = target.split('#', 1)[0]
            if local and not (file.parent / local).exists():
                missing.append({'file': str(relative), 'target': target})
    changed = []
    inputs = None
    if args.baseline:
        manifest_file = (root / args.baseline).resolve()
        if not manifest_file.is_relative_to(root):
            parser.error('baseline must be inside project')
        manifest = json.loads(manifest_file.read_text(encoding='utf-8'))
        inputs = len(manifest)
        for relative, expected in manifest.items():
            file = (root / relative).resolve()
            if not file.is_relative_to(root) or not file.is_file():
                changed.append(relative)
            elif hashlib.sha256(file.read_bytes()).hexdigest() != expected:
                changed.append(relative)
    print(json.dumps({'local_links_checked': checked, 'missing_links': missing,
                      'business_inputs_checked': inputs, 'business_inputs_changed': changed},
                     ensure_ascii=False, indent=2))
    return int(bool(missing or changed))


if __name__ == '__main__':
    raise SystemExit(main())
