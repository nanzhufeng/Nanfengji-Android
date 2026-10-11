import importlib.util
import unittest
from pathlib import Path
spec = importlib.util.spec_from_file_location("category_recovery", Path(__file__).with_name("prepare-category-migration-recovery.py"))
recovery = importlib.util.module_from_spec(spec); spec.loader.exec_module(recovery)

class RecoveryPlanTest(unittest.TestCase):
    def directory(self):
        return [{"key": f"l2:FOOD:default:{i}", "name": name, "level": 2, "l1": "FOOD", "updatedAt": 10}
                for i, name in enumerate(["早中晚餐", "正餐", "烟酒茶", "零食水果", "外卖"])]
    def record(self, category="零食水果", updated=20):
        return {"id": 1, "l1": "FOOD", "l2": category, "createdAt": 10, "updatedAt": updated, "identity": "a" * 64}
    def test_preexisting_legacy_manual_correction_can_recover_a_merged_class(self):
        legacy = {"expenseId": 1, "createdAt": 30, "correctedL1": "FOOD", "correctedL2": "外卖"}
        patches, summary = recovery.prepare({}, [self.record()], [], self.directory(), 100, legacy_corrections=[legacy])
        self.assertEqual("外卖", patches[0]["restoredL2"])
        self.assertEqual(1, summary["evidence_sources"]["legacy-saved-correction"])
    def test_a_completed_repair_is_not_inverted_again_when_original_sources_are_missing(self):
        repaired = {"expenseId": 1, "l1": "FOOD", "restoredL2": "烟酒茶", "updatedAt": 20, "identity": "a" * 64}
        patches, summary = recovery.prepare({}, [self.record("烟酒茶")], [], self.directory(), 100, repair_records=[repaired])
        self.assertEqual([], patches)
        self.assertEqual(1, summary["preserved"]["already_verified_repair"])
    def test_a_changed_record_with_a_prior_repair_is_never_guessed_again(self):
        repaired = {"expenseId": 1, "l1": "FOOD", "restoredL2": "外卖", "updatedAt": 20, "identity": "a" * 64}
        patches, summary = recovery.prepare({}, [self.record("烟酒茶")], [], self.directory(), 100, repair_records=[repaired])
        self.assertEqual([], patches)
        self.assertEqual(1, summary["preserved"]["preserved_changed_after_repair"])

    def test_new_custom_directory_entries_do_not_block_a_proven_original_layout(self):
        custom = {"key": "custom-food", "name": "自建食品", "level": 2, "l1": "FOOD", "builtIn": False, "updatedAt": 110}
        patches, _ = recovery.prepare({}, [self.record("烟酒茶")], [], self.directory() + [custom], 100)
        self.assertEqual("零食水果", patches[0]["restoredL2"])

    def test_retired_drink_label_is_merged_even_for_recent_rows(self):
        patches, summary = recovery.prepare({}, [self.record("饮料", 110)], [], self.directory(), 100)
        self.assertEqual("烟酒茶", patches[0]["restoredL2"])
        self.assertEqual(1, summary["evidence_sources"]["explicit-retired-label-merge"])
    def test_custom_category_using_a_retired_label_is_preserved(self):
        custom = {"key": "custom-drinks", "name": "饮料", "level": 2, "l1": "FOOD", "builtIn": False, "updatedAt": 10}
        patches, _ = recovery.prepare({}, [self.record("饮料")], [], self.directory() + [custom], 100)
        self.assertEqual([], patches)
    def test_retired_transport_label_is_merged_without_classifying_a_record(self):
        row = dict(self.record("加油停车", 110), l1="TRANSPORT")
        patches, _ = recovery.prepare({}, [row], [], self.directory(), 100)
        self.assertEqual("充电加油停车", patches[0]["restoredL2"])

    def test_many_to_one_corruption_cannot_be_globally_reversed(self):
        patches, summary = recovery.prepare({}, [self.record()], [], self.directory(), 100)
        self.assertEqual([], patches); self.assertEqual(1, summary["preserved"]["unresolved_merged_food"])
    def test_only_proven_unique_inverse_can_recover_without_a_snapshot(self):
        patches, _ = recovery.prepare({}, [self.record("烟酒茶")], [], self.directory(), 100)
        self.assertEqual("零食水果", patches[0]["restoredL2"])
    def test_post_incident_edits_are_preserved(self):
        patches, summary = recovery.prepare({}, [self.record("烟酒茶", 101)], [], self.directory(), 100)
        self.assertEqual([], patches); self.assertEqual(1, summary["preserved"]["preserved_new_or_later_edited"])
    def test_saved_correction_proves_merged_category_and_new_backfill_does_not(self):
        old = {"id": 1, "expenseId": 1, "revision": 1, "createdAt": 30, "updatedAt": 30, "correctedL1": "FOOD", "correctedL2": "外卖"}
        new = dict(old, id=2, revision=2, createdAt=110, correctedL2="零食水果")
        patches, _ = recovery.prepare({}, [self.record()], [old, new], self.directory(), 100)
        self.assertEqual("外卖", patches[0]["restoredL2"])
    def test_directory_changes_block_slot_inversion(self):
        directory = self.directory(); directory[2]["updatedAt"] = 110
        patches, _ = recovery.prepare({}, [self.record("烟酒茶")], [], directory, 100)
        self.assertEqual([], patches)
    def test_unedited_confirmed_save_can_prove_the_original_classification(self):
        draft = {"expenseId": 1, "l1": "FOOD", "l2": "早中晚餐", "createdAt": 9, "confirmedAt": 25}
        patches, _ = recovery.prepare({}, [self.record()], [], self.directory(), 100, [draft])
        self.assertEqual("早中晚餐", patches[0]["restoredL2"])

if __name__ == "__main__": unittest.main()
