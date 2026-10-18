#!/usr/bin/env python3
"""Read-only local Markdown links, optional heading anchors, and frozen input checks.

No network access; this does not validate reference-style links or natural-language
claims. Anchor checks support ATX headings, duplicate heading suffixes and HTML ids.
"""
import argparse
import hashlib
import json
import re
import unicodedata
from collections import Counter
from pathlib import Path
from urllib.parse import unquote


def prose(content):
    """Exclude fenced examples, which are neither navigable links nor headings."""
    lines = []
    fence = None
    for line in content.splitlines():
        match = re.match(r'^\s{0,3}(`{3,}|~{3,})', line)
        if match:
            token = match.group(1)
            if fence is None:
                fence = token
            elif token[0] == fence[0] and len(token) >= len(fence):
                fence = None
            lines.append('')
        elif fence is None:
            lines.append(line)
    return '\n'.join(lines)


def anchors(content):
    visible = prose(content)
    result = set(re.findall(r'<a\s+(?:[^>]*?\s)?(?:id|name)=[\"\']([^\"\']+)[\"\']', visible, re.I))
    counts = Counter()
    for match in re.finditer(r'^\s{0,3}#{1,6}\s+(.+?)\s*#*\s*$', visible, re.M):
        title = re.sub(r'\[([^\]]+)\]\([^)]+\)', r'\1', match.group(1))
        title = re.sub(r'<[^>]+>', '', title).strip().lower()
        title = ''.join(c for c in title if c in '-_ ' or c.isalnum() or unicodedata.category(c).startswith('M'))
        slug = re.sub(r'\s', '-', title)
        suffix = counts[slug]
        counts[slug] += 1
        result.add(slug if suffix == 0 else f'{slug}-{suffix}')
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--project-root', type=Path, required=True)
    parser.add_argument('--baseline', type=Path, help='JSON path-to-SHA256 source-input manifest')
    parser.add_argument('--check-anchors', action='store_true', help='Check local Markdown ATX/HTML fragments too')
    parser.add_argument('files', type=Path, nargs='+', help='Markdown files relative to project root')
    args = parser.parse_args()
    root = args.project_root.resolve()
    missing = []
    missing_anchors = []
    checked = 0
    anchor_count = 0
    anchor_cache = {}
    for relative in args.files:
        file = (root / relative).resolve()
        if not file.is_relative_to(root) or not file.is_file():
            missing.append({'file': str(relative), 'reason': 'missing or outside project'})
            continue
        content = prose(file.read_text(encoding='utf-8'))
        for match in re.finditer(r'\[[^\]]*\]\(([^)]+)\)', content):
            target = match.group(1).strip().strip('<>')
            if re.match(r'^[A-Za-z][A-Za-z0-9+.-]*:', target):
                continue
            local, _, fragment = target.partition('#')
            local_file = (file.parent / unquote(local)).resolve() if local else file
            if local:
                checked += 1
                if not local_file.exists():
                    missing.append({'file': str(relative), 'target': target})
                    continue
            if args.check_anchors and fragment and local_file.suffix.lower() == '.md':
                anchor_count += 1
                if local_file not in anchor_cache:
                    anchor_cache[local_file] = anchors(local_file.read_text(encoding='utf-8'))
                if unquote(fragment) not in anchor_cache[local_file]:
                    missing_anchors.append({'file': str(relative), 'target': target})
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
                      'anchors_checked': anchor_count, 'missing_anchors': missing_anchors,
                      'business_inputs_checked': inputs, 'business_inputs_changed': changed},
                     ensure_ascii=False, indent=2))
    return int(bool(missing or missing_anchors or changed))


if __name__ == '__main__':
    raise SystemExit(main())
