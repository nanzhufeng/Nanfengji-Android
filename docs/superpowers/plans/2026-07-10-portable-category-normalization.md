<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Portable Category Normalization Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ensure portable ledger export and CSV/XLSX re-import emit only categories valid in the current catalog.

**Architecture:** `CategoryCatalog` owns one pure normalization helper for a stored L1/L2 pair. Portable export and both portable import routes call that helper, leaving non-category fields untouched.

**Tech Stack:** Kotlin, Android instrumentation tests, JUnit4, Gradle, adb.

## Global Constraints

- Preserve all pre-existing worktree changes; do not revert, clean, stage, commit, uninstall, clear app data, or run `connectedDebugAndroidTest`.
- Valid current L1/L2 pairs remain unchanged.
- Blank, legacy, or out-of-catalog L2 falls back to the current L1 default; income uses a legal first entry from its current income group.
- Amount, raw text, account name, and import evidence remain byte-for-byte unchanged by category normalization.
- Device validation uses direct instrumentation, debug APK overlay install, then reopens the visible App.

---

### Task 1: Write portable CSV/XLSX negative regression tests

**Files:**
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerRoundTripInstrumentedTest.kt`
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerFormatInstrumentedTest.kt`

- [ ] Add CSV fixtures with an expense `SHOPPING/General` and an income `INCOME/""`, then assert imported L2 values are `CategoryCatalog.defaultL2(SHOPPING)` and a valid income-group default while amount, rawText, accountName, and importEvidence are retained.
- [ ] Add equivalent XLSX portable fixtures and assertions.
- [ ] Run the two direct instrumentation classes and confirm the new assertions fail because the current code preserves invalid L2 values.

### Task 2: Implement the shared normalization boundary

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerFormat.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt`

- [ ] Add `CategoryCatalog.normalizeStoredChoice(l1, l2): CategoryChoice`, preserving a valid pair and selecting the current L1 default otherwise.
- [ ] Normalize the category only at `PortableLedgerFormat.row`, `CsvImporter.parsePortableRows`, and `XlsxImporter.parsePortableRows`.
- [ ] Re-run the direct instrumentation classes and confirm green.

### Task 3: Document, validate, and restore App visibility

**Files:**
- Modify: `docs/local-build-and-device-check.md`
- Create: `C:\Users\Administrator\Documents\软件开发\.worktrees\expense-capture-system\.superpowers\sdd\portable-category-normalization-report.md`

- [ ] Record ImageImportInstrumentedTest OK (61 tests), the focused 27-test run, and direct instrumentation examples for the three migration/catalog classes.
- [ ] Compile and assemble the debug and android-test APKs; use `adb install -r` for overlay installation; run the focused direct instrumentation command; reinstall the debug APK and start `MainActivity`.
- [ ] Record exact commands, test totals, app recovery evidence, changed files, and exclusions in the report.

## Plan Self-Review

- Coverage: all three portable boundaries, the two requested negative formats, valid-pair preservation, document updates, device recovery, and final report are included.
- Scope: no unrelated category mapping, database migration, or data cleanup is introduced.
- User constraint: no commit step is included.
