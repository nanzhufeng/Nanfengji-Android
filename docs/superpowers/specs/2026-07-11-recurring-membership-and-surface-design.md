<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Recurring Membership And Surface Design

**Status:** user-approved design; implementation has not started.

## Goal

Add a local-first recurring membership feature that creates trustworthy monthly or yearly expense records, and give the four primary screens a quiet neutral surface that lets their existing white cards read as clear content groups.

## Membership plans

### Plan fields

Each plan stores a short display name, merchant or platform, amount, currency/region, account, optional concise note, L2 category, recurrence, billing date, start date, enabled state, and timestamps. L1 is fixed to `会员订阅`; L2 defaults to AI 工具会员 or 其他会员 and remains editable.

Monthly plans store a day of month. Yearly plans store month and day. A monthly day that does not exist uses that month's final day. A February 29 yearly plan uses February's final day in non-leap years.

Plans are managed from a new Settings entry: active plans show the next charge date and amount; users can create, edit, pause, resume, or archive them. Archiving never removes generated ledger rows.

### Execution and recovery

Use one unique, persistent WorkManager check plus a reconciliation check when the app starts or returns to foreground. The worker is intentionally not presented as exact-minute scheduling: Android may defer background work. Reconciliation considers all due periods from a plan's start date through today and creates each missing occurrence exactly once.

An occurrence table uses a unique `(planId, periodKey)` constraint, where monthly keys are `YYYY-MM` and yearly keys are `YYYY`. Creation of the occurrence and the associated expense runs in one Room transaction. This makes delayed workers, repeated app launches, and retries idempotent.

Pause prevents future occurrence generation. Resuming starts from the resume date and does not create occurrences for the paused interval. Editing changes only future occurrence content; historical expense rows remain as recorded.

### Ledger and evidence

Generated rows use a dedicated subscription-plan source, `EXPENSE`, and `includedInSpending = true`; they appear in the full ledger, calendar, charts, and normal spending totals. Their concise note contains only the merchant/platform and plan name or service detail. Plan configuration and execution diagnostics stay outside the visible note.

Future screenshot or supported-notification capture may match a generated occurrence when plan, currency, exact amount, normalized merchant/platform, and the planned period agree. A match attaches evidence to the existing row and blocks a second expense. Any conflict keeps evidence for review and does not overwrite the plan amount or generated row.

CSV/XLSX export carries the generated ledger rows as normal entries. The portable ledger format additionally includes plans and occurrence links so backup/restore preserves automatic behavior without duplicating past periods.

## Data boundaries

Add `SubscriptionPlanEntity` and `SubscriptionOccurrenceEntity`, their DAO and repository boundary, a Room version migration, a subscription scheduler/coordinator, and a background worker. The worker receives no private transaction data in WorkManager input; it resolves local plans through Room.

The coordinator is the only component allowed to create an occurrence. It receives a clock in tests, computes due periods deterministically, writes the expense and occurrence atomically, and returns explainable outcomes such as created, already-recorded, paused, or not-due.

## User flow

1. Settings shows a "会员订阅" entry beside existing account-maintenance tools, with the active-plan count and nearest charge date.
2. The plan list separates active and paused plans. A compact card shows name, amount/currency, cadence, next date, and a pause/resume control.
3. Create/edit is a focused sheet: service name, amount, currency/account, monthly or yearly cadence, billing date, start date, L2 category, and concise note. Save validates direct amount/date evidence before writing.
4. At a due period, the app generates one ledger row. When background execution was delayed, the next foreground or worker check catches up silently and safely.
5. Ledger rows identify their source as subscription plan, while preserving the existing list metadata order and spending-statistics rules.

## Surface design: option A

The app root background for Home, Ledger, Charts, and Settings changes from near-white to a cool neutral grey `#F3F5F7`. Existing white cards remain white. Their outline is cooled slightly and their shadows are reduced to a soft, restrained separation; typography, category colors, chart colors, card radius, navigation geometry, and the Home hero remain unchanged.

Use the existing launcher image as the only decorative source. Render one enlarged, low-opacity watermark in a page corner behind scroll content, approximately 3–5% opacity, clipped outside text and card bodies. Do not tile it, add a new illustration, or force it onto pages with insufficient quiet space. It is a background signature, not content.

The wide-screen layout keeps its current information-first behavior: more complete amounts, stable controls, and existing two-column rules where already defined. The neutral background must not turn spare foldable space into decorative expansion.

## Verification

### Automated

- Due-period calculation: ordinary month, short month, leap year, overdue recovery, paused interval, resume, and yearly dates.
- Idempotency: repeated scheduler/foreground checks create one occurrence and one expense.
- Edit/archive: historical expenses remain unchanged; archived plans do not schedule future periods.
- Match insurance: compatible capture associates with an occurrence; mismatch is not silently merged.
- Room migration and portable-ledger round trip preserve existing data and subscription plans.
- UI layout checks cover narrow and expanded widths for the plan entry/list and ensure the four-screen surface color is shared.

### Device

- Build the Debug APK, overlay-install it on the visible emulator, and relaunch the app without clearing data.
- Create monthly and yearly plans, inspect next dates, force a safe deterministic due-date test path, and verify one ledger row, calendar/statistics inclusion, repeat-check stability, pause/resume, edit, archive, and backup content.
- Compare pre/post screenshots of all four primary screens at the same emulator size. Verify grey margins expose white cards, the watermark remains subordinate, and existing chart, calendar, bottom-navigation, and foldable-layout constraints remain intact.

## Out of scope

- Exact-to-the-minute payment alarms or claiming that Android guarantees them.
- Cloud sync, bank-account authentication, or requiring screenshot/notification capture for subscription plans.
- Deleting user-generated ledger rows or automatically changing a recorded amount based on later evidence.
