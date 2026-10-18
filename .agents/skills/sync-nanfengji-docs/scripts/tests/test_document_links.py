"""Exercise documentation links at the public CLI, without touching product input."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / 'validate_docs.py'


class DocumentLinkTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def check(self, source, target, anchors=True):
        (self.root / 'source.md').write_text(source, encoding='utf-8')
        (self.root / 'target.md').write_text(target, encoding='utf-8')
        command = [sys.executable, str(SCRIPT), '--project-root', str(self.root)]
        if anchors:
            command.append('--check-anchors')
        result = subprocess.run(command + ['source.md'], capture_output=True, text=True)
        return result.returncode, json.loads(result.stdout) if result.stdout else {}

    def test_unicode_heading_and_duplicate_heading_fragments_resolve(self):
        code, _ = self.check('[中文](target.md#当前状态) [再次](target.md#repeat-1)',
                             '# 当前状态\n## Repeat\n## Repeat\n')
        self.assertEqual(0, code)

    def test_removed_heading_is_a_reported_broken_anchor(self):
        code, result = self.check('[旧入口](target.md#removed)', '# New\n')
        self.assertNotEqual(0, code)
        self.assertTrue(result.get('missing_anchors'))

    def test_fenced_examples_are_not_real_links_or_headings(self):
        code, _ = self.check('```markdown\n[example](not-a-real-file.md)\n```\n[real](target.md#real)', '# Real\n')
        self.assertEqual(0, code)

    def test_explicit_html_anchor_is_supported(self):
        code, _ = self.check('[entry](target.md#stable-entry)', '<a id="stable-entry"></a>\n# Renamed\n')
        self.assertEqual(0, code)

    def test_directory_artifact_link_is_valid(self):
        (self.root / 'evidence').mkdir()
        code, _ = self.check('[evidence](evidence/)', '# Target\n')
        self.assertEqual(0, code)

    def test_original_file_only_mode_keeps_its_public_behavior(self):
        code, result = self.check('[old](target.md#not-checked)', '# New\n', anchors=False)
        self.assertEqual(0, code)
        self.assertEqual([], result['missing_links'])


if __name__ == '__main__':
    unittest.main()
