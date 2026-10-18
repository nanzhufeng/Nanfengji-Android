"""Black-box regression tests for unsafe live contract routing and stale wording."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / 'check_contract_registry.py'


class ContractRegistryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.data = {'schema': 1, 'scope': ['*.md'],
                     'roles': ['contract', 'reference', 'history', 'index'],
                     'owners': {'topic': 'owner.md'}, 'documents': []}
        self.add('owner.md', 'contract', 'owner.md')
        self.add('index.md', 'index', 'index.md')
        self.add('consumer.md', 'reference', 'owner.md')

    def add(self, path, role, authority, body=''):
        (self.root / path).write_text(
            f'<!-- nanfengji-contract-role: {role} -->\n[合同索引](index.md)\n{body}',
            encoding='utf-8')
        self.data['documents'].append({'path': path, 'role': role, 'authority': authority})

    def check(self):
        path = self.root / 'docs/contracts/registry.json'
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(self.data), encoding='utf-8')
        result = subprocess.run([sys.executable, str(SCRIPT), '--project-root', str(self.root)],
                                capture_output=True, text=True, check=False)
        return result.returncode, json.loads(result.stdout)

    def test_valid_single_owner_and_routes_pass(self):
        self.assertEqual(0, self.check()[0])

    def test_unowned_current_contract_is_rejected(self):
        self.add('parallel.md', 'contract', 'parallel.md')
        self.assertNotEqual(0, self.check()[0])

    def test_live_route_must_not_end_at_historical_evidence(self):
        self.add('old.md', 'history', 'index.md')
        self.data['documents'][2]['authority'] = 'old.md'
        self.assertNotEqual(0, self.check()[0])

    def test_reference_cycle_cannot_hide_behind_existing_files(self):
        self.add('loop.md', 'reference', 'consumer.md')
        self.data['documents'][2]['authority'] = 'loop.md'
        self.assertNotEqual(0, self.check()[0])

    def test_missing_owning_source_is_rejected(self):
        self.data['source_bindings'] = {'topic': ['app/MissingOwner.kt']}
        self.assertNotEqual(0, self.check()[0])

    def test_registered_stale_live_phrase_is_rejected(self):
        (self.root / 'owner.md').write_text((self.root / 'owner.md').read_text() + '\n当前不取图、不识别、不入账')
        self.data['live_text_guards'] = [{'path': 'owner.md', 'forbidden': ['当前不取图、不识别、不入账']}]
        self.assertNotEqual(0, self.check()[0])

    def test_same_old_phrase_remains_allowed_in_historical_evidence(self):
        self.add('old.md', 'history', 'index.md', '当前不取图、不识别、不入账')
        self.data['live_text_guards'] = [{'path': 'old.md', 'forbidden': ['当前不取图、不识别、不入账']}]
        self.assertEqual(0, self.check()[0])

    def test_latest_semantic_audit_must_be_a_registered_history_record(self):
        self.data['latest_semantic_audit'] = 'consumer.md'
        self.assertNotEqual(0, self.check()[0])


if __name__ == '__main__':
    unittest.main()
