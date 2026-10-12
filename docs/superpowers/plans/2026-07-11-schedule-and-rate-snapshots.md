<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Schedule Simplification and Exchange-Rate Snapshot Plan

**Goal:** Simplify recurring-plan dates, restore stock Android text selection, and replace fixed foreign-currency constants with persisted daily CNY reference-rate snapshots.

**Architecture:** Monthly plans retain a date selector; yearly plans derive the annual date from the start date. A stock `EditText` configuration replaces the modified shared input. Expenses gain immutable conversion snapshots sourced from a cache-backed daily reference-rate client; missing snapshots remain explicitly pending rather than using fixed guessed rates.

## Tasks

### 1. Recurring-plan schedule UI
- [ ] Test month/year schedule interpretation.
- [ ] Hide effective start for monthly plans, replace monthly free text with day dropdown, and remove account input.
- [ ] For yearly plans, save start date as billing month/day and hide redundant fields.

### 2. Native selection regression
- [ ] Remove the `setTextIsSelectable(true)` divergence and lock the original 记一笔 EditText configuration with a regression test.
- [ ] Validate the system long-press menu on Find N5 without editing user content.

### 3. Daily rate snapshots
- [ ] Add failing unit tests for snapshot conversion, no-fixed-rate fallback, and historical cache behavior.
- [ ] Add Room schema/migrations for expense snapshots and daily rate cache.
- [ ] Fetch CNY daily reference quotes from Frankfurter/ECB-compatible endpoint only when needed; persist quote source/date/rate.
- [ ] Backfill missing historical foreign-currency rows in a network-constrained worker.
- [ ] Use saved snapshots for all totals; mark unresolved foreign rows as pending rather than guessing.

### 4. Verification
- [ ] Compile and run targeted JVM tests in an ASCII mirror.
- [ ] Overlay-install emulator then Find N5; verify schedule controls, native copy, preserved historical data, and no crash.
