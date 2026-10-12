<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Android Screenshot Ledger Debugging Skill Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Create a user-level, project-independent Skill that diagnoses and validates Android screenshot-ledger capture failures across discovery, OCR, evidence, financial classification, deduplication, persistence, UI, statistics, overlay, and cleanup.

**Architecture:** Keep the trigger and mandatory workflow in a concise `SKILL.md`. Put detailed evidence boundaries, platform-specific knowledge, and device acceptance criteria in three one-level reference files loaded only when relevant. Generate standard Codex UI metadata and validate the installed user-level directory with the official skill tools.

**Tech Stack:** Codex user skills, Markdown, YAML, Python-based `init_skill.py` and `quick_validate.py`, Android/ADB diagnostic conventions.

## Global Constraints

- Install under `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers` for cross-project discovery.
- Do not include a package name, device serial, absolute Android project path, private account data, or project-specific class/table names as requirements.
- Preserve the strict chain: screenshot file → MediaStore → background service → work queue → OCR → evidence → event type → dedup → persistence → ledger UI → statistics → overlay/deletion.
- Never infer success from gallery state, permissions, service liveness, or an `IMPORTED` log alone.
- Never guess amounts, restore decimal points from magnitude, force totals, or broaden a time window as the only dedup signal.
- Keep user-facing core notes separate from full OCR/notification/file evidence.
- Treat unverified WeChat, Bank of China, and JD Baitiao formats as hypotheses until real-device samples complete the acceptance matrix.
- Do not use subagents in this session; perform structural validation and manual scenario scoring inline.

---

### Task 1: Establish baseline scenarios and initialize the Skill

**Files:**
- Create: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\SKILL.md`
- Create: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\agents\openai.yaml`
- Create directory: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\references`

**Interfaces:**
- Consumes: confirmed design at `docs/superpowers/specs/2026-07-11-debugging-android-screenshot-ledgers-design.md`
- Produces: standard Skill directory ready for content and validation

- [ ] **Step 1: Record the no-Skill baseline failures used as RED evidence**

Use these five already-observed failure patterns as the baseline rubric:

```text
1. Permission/AppOps was treated as proof that the overlay appeared.
2. A missing periodic log was treated as proof that ColorOS froze the process.
3. Generic OCR parsing overrode stronger payment-detail evidence and produced merchant “说明”.
4. IMPORTED was treated as complete before checking ledger visibility and spending totals.
5. Repeated user screenshots were requested before automated background replay was exhausted.
```

Expected: each pattern violates at least one boundary or acceptance rule in the confirmed design.

- [ ] **Step 2: Verify the target directory does not already exist**

Run:

```powershell
Test-Path -LiteralPath 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers'
```

Expected: `False`. If `True`, stop and inspect the existing Skill instead of overwriting it.

- [ ] **Step 3: Initialize the standard Skill structure**

Run:

```powershell
python 'C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\init_skill.py' `
  debugging-android-screenshot-ledgers `
  --path 'C:\Users\Administrator\.codex\skills' `
  --resources references `
  --interface 'display_name=Android 截图记账调试' `
  --interface 'short_description=排查后台截图、OCR、去重、入账与统计全链路问题' `
  --interface 'default_prompt=Use $debugging-android-screenshot-ledgers 排查这次 Android 截图记账故障并完成实机闭环验证。'
```

Expected: `SKILL.md`, `agents/openai.yaml`, and `references/` are created without placeholder example files.

- [ ] **Step 4: Inspect generated files before editing**

Run:

```powershell
Get-ChildItem -LiteralPath 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers' -Recurse
Get-Content -LiteralPath 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\agents\openai.yaml' -Encoding UTF8
```

Expected: quoted YAML strings, `$debugging-android-screenshot-ledgers` in `default_prompt`, and no assets/scripts directories.

---

### Task 2: Write the concise core workflow

**Files:**
- Modify: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\SKILL.md`

**Interfaces:**
- Consumes: three reference filenames defined by this plan
- Produces: automatic trigger metadata and mandatory diagnostic workflow

- [ ] **Step 1: Replace the generated template with the complete Skill**

Write this structure and content:

```markdown
---
name: debugging-android-screenshot-ledgers
description: "Use when Android screenshot-based ledger capture is delayed, only runs after opening the app, misses or misclassifies OCR, fails to show overlays, creates duplicate transactions, records wrong event types, or disagrees with persistence, ledger UI, notes, or spending statistics."
---

# Debugging Android Screenshot Ledgers

## Core rule

Prove every boundary. A screenshot is not successfully handled until discovery, evidence, persistence, user-visible ledger state, statistics, and feedback agree.

**REQUIRED BACKGROUND:** Use `deep-debugging-workflow` or `superpowers:systematic-debugging` before editing code. Use `superpowers:test-driven-development` for every behavior change and `superpowers:verification-before-completion` before reporting success.

## Workflow

1. Preserve the dirty worktree and installed app data. Read project handoff and device-safety rules.
2. Reproduce once; then read the actual new image, MediaStore row, service state, logs, and evidence storage directly. Do not keep asking the user to screenshot.
3. Trace: file → MediaStore/watermark → service/observer → queue → OCR candidates → merged evidence → event type → dedup → persistence → ledger UI/statistics → overlay/deletion.
4. At each boundary record input, output, elapsed time, and the first missing or incorrect value. Change only the verified failing layer.
5. Extract direct evidence: status, exact amount/decimal, currency, merchant/payee, product/service, transaction time, platform/account clues, and order anchors. Platform names are clues, never sufficient classification.
6. Separate `EXPENSE`, `TRANSFER`, `REPAYMENT`, `REFUND`, `INCOME`, and `ABNORMAL`. Keep concise notes separate from full raw evidence.
7. Write a real-sample regression before implementation. Never guess decimals, force totals, or dedup only by amount/time.
8. Validate on-device with the app backgrounded: first capture, overlay window, duplicate replay, Room row, ledger display, note, and spending totals.
9. Clean only artifacts created by the test. Never directly delete user ledger data; pending/rejected evidence is retained.
10. After two failed fixes, stop patching and re-audit lifecycle, ownership, and parser precedence.

## References

- Read `references/evidence-boundaries.md` when locating the failed layer or choosing diagnostics.
- Read `references/platform-adapters.md` when adding or evaluating a payment platform.
- Read `references/device-validation.md` before any completion claim or device mutation.

## Stop conditions

- No direct decimal evidence → review, not import.
- Conflicting amount, merchant, status, or order identity → preserve evidence and require review.
- Only permission/service/log evidence exists → diagnosis incomplete.
- `IMPORTED` without correct UI and statistics → not complete.
```

- [ ] **Step 2: Check size and forbidden project bindings**

Run:

```powershell
$file='C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\SKILL.md'
(Get-Content -LiteralPath $file -Raw -Encoding UTF8 | Measure-Object -Word).Words
rg -n 'com\.nanzhufeng|3B157F|ExpenseCaptureSystem|ScreenshotEvidenceCoordinator' $file
```

Expected: under 500 words; `rg` returns no matches.

---

### Task 3: Add evidence and platform references

**Files:**
- Create: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\references\evidence-boundaries.md`
- Create: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\references\platform-adapters.md`

**Interfaces:**
- Consumes: the core workflow’s boundary and platform adapter concepts
- Produces: detailed diagnostic lookup and extensible platform knowledge

- [ ] **Step 1: Write `evidence-boundaries.md`**

Include these exact sections:

```markdown
# Evidence Boundaries

## Safety first
- Discover package, device, paths, permissions, database/evidence model, and existing changes before commands.
- Use overlay install only unless the user explicitly authorizes uninstall/clear/reset.
- Never use gallery presence as processing proof; inspect evidence/persistence.

## Boundary matrix
| Boundary | Prove | Typical failure | Minimum diagnostic |
| File | New image exists with a trustworthy timestamp/path | wrong directory, black/privacy frame | list newest files and inspect image |
| MediaStore | row, ID, relative path, date units, watermark eligibility | Pictures/DCIM mismatch, delayed scan | parameterized content query or app diagnostic |
| Lifecycle | service/observer owns work outside Activity | only processes after opening app | service state plus background timeline |
| Queue | events continue and one reconciliation completes | worker blocked or duplicate scans | begin/end stage timing |
| OCR | candidate texts and crop/spatial origins | split evidence, damaged labels | sanitized candidate summary |
| Evidence | direct amount/status/merchant/product/time | generic parser wins, guessed amount | compare specialized and generic evidence |
| Finance | correct event type and included flag | transfer/repayment counted as spending | inspect persisted event and totals |
| Dedup | same order vs distinct order is explainable | merchant OCR drift or amount-only match | order ID, item count, product/time anchors |
| Persistence | evidence and ledger link agree | IMPORTED log without correct row | query through app/DAO/debug surface |
| UI/statistics | all ledger visible; totals include only spending | non-expense hidden or counted | read UI hierarchy and day/month totals |
| Feedback/deletion | actual overlay window; policy-safe cleanup | permission mistaken for display | WindowManager plus artifact check |

## Diagnostic order
Start with read-only commands. Add temporary stage logs only after existing evidence cannot locate the boundary. Remove sensitive/raw OCR logs before final build.

## Hypothesis limit
Keep at most three ranked, falsifiable hypotheses. After two unsuccessful fixes, return to lifecycle and data-priority assumptions.
```

- [ ] **Step 2: Write `platform-adapters.md`**

Include a common adapter contract followed by these platform entries:

```markdown
# Platform Adapters

## Adapter contract
For each platform record page types, stable direct anchors, dangerous ambiguities, event-type rules, dedup anchors, real-device samples, and unverified boundaries. Package name/account/region never determines life category alone.

## Alipay reference
- Verified patterns: completed bill detail can split merchant, negative decimal amount, status, product, and time across OCR candidates.
- Specialized direct evidence must outrank a low-quality generic parse.
- Preserve CNY paid amount, foreign face value/currency, merchant, product, and payment time.
- Gift cards/stored value are `TRANSFER`; utilities with completed status are `EXPENSE`.
- Generic merchant labels such as “说明” are not acceptable when an amount-adjacent merchant is readable.

## WeChat
- Separate merchant payment from personal transfer, red packet, refund, and balance movement.
- Capture payment method only as evidence. Require real amount, completion state, and merchant/product before `EXPENSE`.
- Status and page layouts remain unverified until real-device samples and duplicate replay pass.

## Bank of China
- Separate card purchase, transfer, repayment, income/credit, foreign-currency settlement, and pending authorization.
- Account/card suffix stays in evidence and is excluded from core note.
- Bank app package or “transaction successful” alone is insufficient for `EXPENSE`.
- Layouts and wording remain unverified until real-device samples pass.

## JD Baitiao
- Separate product purchase from Baitiao repayment/refund and ordinary JD/JD Finance pages.
- JD Finance package is not proof of a Baitiao purchase; require explicit product/payment evidence.
- Layouts and wording remain unverified until real-device samples pass.

## Adding another platform
Add only evidence observed in real samples. Mark synthetic cases as synthetic. Do not promote a platform to verified until first import, duplicate replay, UI, totals, and failure/pending cases are checked.
```

- [ ] **Step 3: Check references for privacy and unsupported maturity claims**

Run:

```powershell
rg -n '3B157F|320662|com\.nanzhufeng|已经成熟|全部通过' 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\references'
```

Expected: no matches.

---

### Task 4: Add device acceptance, validate, and register the Skill

**Files:**
- Create: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\references\device-validation.md`
- Verify: `C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\agents\openai.yaml`
- Modify: `docs/dev-handoff.md`

**Interfaces:**
- Consumes: installed Skill and references from Tasks 1–3
- Produces: verified user-level Skill and project handoff pointer

- [ ] **Step 1: Write `device-validation.md`**

Use this acceptance contract:

```markdown
# Device Validation

## Before mutation
Confirm target device/package, preserve app data, inspect dirty worktree, and identify test artifacts. Never default to uninstall, clear data, reset, or instrumentation that may reinstall.

## Acceptance matrix
| Check | Required evidence |
| Background discovery | current foreground app is not the ledger app; new MediaStore ID is observed |
| Latency | timestamps from discovery through decision; no arbitrary “wait before screenshot” instruction |
| OCR/evidence | exact direct amount, status, merchant/product/time evidence or an explicit review reason |
| First result | `IMPORTED`, `TRANSFER`, etc. matches persisted row and included flag |
| Duplicate | replay is `DUPLICATE`; ledger count/totals unchanged |
| Overlay | WindowManager shows the overlay while another app/launcher is foreground |
| Ledger | amount, merchant, currency, time, event label, and concise note are visible |
| Statistics | day/month/year totals include only `includedInSpending=true` |
| Cleanup | only generated test copies are deleted; pending/rejected/user originals remain |

## Reporting boundaries
Report separately: production compile, test-source compile, JVM execution, instrumentation, overlay install, background device replay, UI inspection, and statistics inspection. A failure to initialize a runner is not an assertion failure.

## Completion sentence
State the verified first result, duplicate result, UI row, statistics effect, cleanup result, and any unverified platform boundaries.
```

- [ ] **Step 2: Validate `agents/openai.yaml`**

Run:

```powershell
Get-Content -LiteralPath 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers\agents\openai.yaml' -Encoding UTF8
```

Expected:

```yaml
interface:
  display_name: "Android 截图记账调试"
  short_description: "排查后台截图、OCR、去重、入账与统计全链路问题"
  default_prompt: "Use $debugging-android-screenshot-ledgers 排查这次 Android 截图记账故障并完成实机闭环验证。"
```

- [ ] **Step 3: Run official structural validation**

Run:

```powershell
python 'C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\quick_validate.py' 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers'
```

Expected: validation success with no YAML, naming, or directory errors.

- [ ] **Step 4: Score four application scenarios inline**

For each prompt below, read the Skill and relevant references, then verify the response plan covers every stated acceptance item without inventing platform facts:

```text
A. Alipay: background capture imports, but merchant is “说明” and July total increases for a gift card.
B. WeChat: screenshot exists, no overlay, and opening the ledger app suddenly triggers processing.
C. Bank of China: “交易成功” and amount are visible, but it may be transfer or card purchase.
D. JD Baitiao: two screenshots have the same amount; one is purchase and one is repayment.
```

Expected:

```text
A: parser precedence + TRANSFER + UI/statistics correction + duplicate replay.
B: MediaStore/lifecycle/queue/WindowManager boundaries; no invented WeChat parser rule.
C: evidence retained as review until transaction nature is proven.
D: event type and order evidence precede amount/time dedup.
```

- [ ] **Step 5: Add the Skill pointer to the project handoff**

Append one concise current-priority bullet to `docs/dev-handoff.md`:

```markdown
> - 通用用户级 Skill `debugging-android-screenshot-ledgers` 已安装；后续支付宝、微信、中国银行、京东白条等截图录入故障优先按其证据链和设备验收矩阵处理，平台未获真实样本前不得宣称跑通。
```

- [ ] **Step 6: Final verification**

Run:

```powershell
python 'C:\Users\Administrator\.codex\skills\.system\skill-creator\scripts\quick_validate.py' 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers'
rg -n 'TBD|TODO|placeholder|3B157F|com\.nanzhufeng' 'C:\Users\Administrator\.codex\skills\debugging-android-screenshot-ledgers'
git diff --check
```

Expected: validator succeeds; `rg` has no matches; `git diff --check` exits 0. Do not claim subagent forward-testing or platform device validation beyond Alipay.

Because `C:\Users\Administrator\.codex\skills` is not a configured Git repository, do not create a fake commit for the Skill. Commit only the project handoff update if the user requests repository integration.
