<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Subscription Draft, Copy, and Visibility Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Prevent loss of unfinished subscription input, provide reliable field copying, and clearly expose whether saving generated a ledger entry.

**Architecture:** Store subscription editor drafts in app-private preferences keyed by a new-plan or existing-plan key. Use one reusable copyable text-field component for editable text across the app. Return a structured save outcome from the subscription view model so the screen only closes after a successful save and explains the next concrete action.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, SharedPreferences, Room, coroutines, JVM unit tests.

## Global Constraints

- Keep future subscription occurrences out of real expense statistics until their actual due date.
- Do not clear a draft until Room save and due-date reconciliation both succeed.
- A reliable explicit copy action supplements, rather than replaces, Android text selection.
- Remarks retain only core user-meaningful information.
- Preserve all unrelated dirty worktree changes; do not uninstall or clear app data.

---

### Task 1: Persistent subscription draft model and store

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionEditorDraft.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionEditorDraftStore.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionEditorDraftTest.kt`

**Interfaces:**
- Produces: `SubscriptionEditorDraft.fromPlan(plan)`, `toPlan(basePlan)`, and `SubscriptionEditorDraftStore.load/save/clear(planId)`.

- [x] Write a failing JVM test proving draft values reconstruct an unsaved plan and that a draft key distinguishes a new plan from an existing plan.
- [x] Run the targeted test and verify it fails because the draft model does not exist.
- [x] Implement the immutable draft model and typed preference persistence.
- [x] Run the targeted test and verify it passes in the physical ASCII JVM mirror.

### Task 2: Copyable input field shared by the app

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/CopyableOutlinedTextField.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditBottomSheet.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/CategoryManagerScreen.kt`

**Interfaces:**
- Produces: `CopyableOutlinedTextField(value, onValueChange, label, modifier)` with a clear field-level copy action when nonempty.

- [x] Add a Compose-independent test for the copy action label/availability rule.
- [x] Run it and verify it fails before the shared rule exists.
- [x] Implement the reusable Material 3 field using Android clipboard and migrate the current app input fields.
- [x] Compile Kotlin and verify the test passes.

### Task 3: Save outcome, draft lifecycle, and visible generated rows

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/SubscriptionPlansViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/SubscriptionPlansViewModelTest.kt`

**Interfaces:**
- Produces: `SubscriptionSaveResult(draftPlanId, savedPlanId, createdExpenseIds, nextDueDate)` stored in UI state and used to clear a draft and close the editor.

- [x] Write failing tests for a due-now save reporting created expense IDs and a future save reporting the next due date without claiming that a ledger row exists.
- [x] Run the targeted tests and verify the expected assertion failure.
- [x] Make reconciliation return its result to the view model, update the status message, and retain the editor/draft on failure.
- [x] Add a “查看流水” action after created rows and make a future-plan status state clear in the plan card.
- [x] Run targeted tests and compilation successfully.

### Task 4: Documentation and device validation

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/user-preference-rules.md`
- Create: `C:/Users/Administrator/.codex/memories/extensions/ad_hoc/notes/<timestamp>-copyable-input-rule.md`

- [x] Record the copyable-input rule as an app-wide and future-app design constraint.
- [x] Build the debug APK, overlay-install it only to the emulator, then reopen the app.
- [x] Verify: enter subscription editor, type data, dismiss, reopen, and observe the reliable copy action on a populated field.
- [ ] Device save verification is deliberately deferred: no fake plan or ledger row was written to the user's existing emulator data. The due-now and future save outcomes are covered by JVM regression tests.
