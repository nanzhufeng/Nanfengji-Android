<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Subscription Form Unification Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make recurring-plan classification accurate beyond membership, restore native text copying, and visually align subscription editing with the proven 记一笔 form.

**Architecture:** Add an expense-only L1 category to subscription plans with a Room migration and archive compatibility. Extract the native `EditText` note pattern into a shared input row. Rebuild the subscription editor as a grey-sheet/white-card form with a fixed save bar and an expandable category dropdown.

**Tech Stack:** Kotlin, Jetpack Compose, Android View interop, Room 2.6, JVM tests.

## Global Constraints

- Historical subscription plans default to `MEMBERSHIP` after migration.
- Future plans never create placeholder expenses or affect spending statistics before due date.
- Input must use Android native selection/copy; no separate copy button.
- Preserve all dirty worktree changes, never uninstall or clear app data.

---

### Task 1: Classify generated subscription expenses correctly

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/SubscriptionPlanEntity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinatorTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt`

- [x] Write failing tests proving a communication-plan occurrence writes `L1Category.DIGITAL_SERVICE` and portable archive round-trips its L1 category.
- [x] Run tests and confirm the current hard-coded membership behavior fails.
- [x] Add `l1Category`, Room 12→13 migration defaulting historical plans to membership, and backward-compatible archive rows.
- [x] Run targeted JVM tests successfully.

### Task 2: Extract the proven native input row

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/NativeFormTextField.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditBottomSheet.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/CategoryManagerScreen.kt`
- Delete: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/CopyableOutlinedTextField.kt`

- [x] Write a failing policy test proving native field configuration has no explicit copy affordance.
- [x] Implement shared native EditText row from the existing 记一笔备注 behavior.
- [x] Replace current explicit-copy fields and remove the former copy policy/component.
- [x] Compile Kotlin successfully.

### Task 3: Rebuild the subscription editor

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionEditorDraft.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionEditorDraftTest.kt`

- [x] Write failing tests for category choices excluding non-expense categories and drafts restoring the selected L1 category.
- [x] Change the editor API to receive enabled category groups, remove display-name input, and restore category in drafts.
- [x] Implement a category dropdown at the top of the grey-sheet/white-card editor.
- [x] Put the save control in a fixed bottom action bar while the form body scrolls.
- [x] Compile and run targeted tests successfully.

### Task 4: Documentation and safe device validation

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/user-preference-rules.md`

- [x] Record the design-source and native-copy rules.
- [x] Overlay-install only to the emulator, then Find N5 after emulator checks.
- [x] Verify existing phone plan remains membership; no fake plan or ledger row was written.
