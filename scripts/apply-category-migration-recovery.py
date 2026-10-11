#!/usr/bin/env python3
"""Explicitly apply an already reviewed category-only plan; verifies fresh evidence before and after each batch."""
import argparse, base64, datetime, json, os, subprocess
from pathlib import Path

AUTHORITY = "content://com.nanzhufeng.expensecapture.audit/category-recovery/evidence"
PACKAGE = "com.nanzhufeng.expensecapture"

def run(adb, serial, args):
    result = subprocess.run([str(adb), "-s", serial, *args], capture_output=True, check=True)
    return result.stdout.decode("utf-8")

def evidence(adb, serial):
    raw = run(adb, serial, ["exec-out", "content", "read", "--uri", AUTHORITY])
    assert len(raw.encode()) <= 25 * 1024 * 1024
    lines = [json.loads(line) for line in raw.splitlines() if line.startswith('{"')]
    headers = [r for r in lines if r["kind"] == "header"]
    assert len(headers) == 1
    rows = [r for r in lines if r["kind"] == "ledger"]
    indexed = {r["id"]: r for r in rows}
    assert len(rows) == headers[0]["ledgerRows"] == len(indexed)
    return indexed

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", type=Path, required=True)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--plan", type=Path, required=True)
    parser.add_argument("--journal", type=Path, required=True)
    parser.add_argument("--apply", action="store_true", help="Only use after explicit reviewed repair authorization")
    args = parser.parse_args()
    assert args.plan.stat().st_size <= 10 * 1024 * 1024
    plan = json.loads(args.plan.read_text()); patches = plan["patches"]
    assert len({p["expenseId"] for p in patches}) == len(patches)
    print(json.dumps({"planned": len(patches), "execute": args.apply}, ensure_ascii=False))
    if not args.apply: return
    before = evidence(args.adb, args.serial)
    for p in patches:
        row = before[p["expenseId"]]
        assert (row["l1"], row["l2"], row["updatedAt"], row["identity"]) == (
            p["expectedL1"], p["expectedL2"], p["updatedAt"], p["identity"]), "Current record changed; no batches started"
    fd = os.open(args.journal, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%d%H%M%S%f")
    changed = 0
    with os.fdopen(fd, "w") as journal:
        for start in range(0, len(patches), 150):
            batch = patches[start:start + 150]
            batch_id = f"category-{stamp}-{start // 150}"
            payload = base64.b64encode(json.dumps({"batchId": batch_id, "patches": batch},
                ensure_ascii=False, separators=(",", ":")).encode()).decode()
            assert len(payload) < 100_000
            result = run(args.adb, args.serial, ["shell", "am", "broadcast", "--user", "0",
                "-n", PACKAGE + "/.data.recovery.CategoryRecoveryReceiver", "-a",
                PACKAGE + ".CATEGORY_MIGRATION_RECOVERY", "--es", "operation", "apply", "--es", "payload", payload])
            journal.write(json.dumps({"batchId": batch_id, "rows": len(batch), "result": result}, ensure_ascii=False) + "\n")
            journal.flush(); os.fsync(journal.fileno())
            assert "Broadcast completed: result=1" in result, "Batch rejected; stop and inspect category journal"
            after = evidence(args.adb, args.serial)
            assert after.keys() == before.keys(), "Ledger changed concurrently; stop remaining batches"
            targets = {p["expenseId"]: p["restoredL2"] for p in batch}
            for rid, original in before.items():
                expected = dict(original)
                if rid in targets: expected["l2"] = targets[rid]
                assert after[rid] == expected, "Post-write evidence mismatch; stop remaining batches"
            before = after; changed += len(batch)
            print(json.dumps({"verified": changed, "total": len(patches), "batchId": batch_id}), flush=True)
    print(json.dumps({"verified": changed, "completed": True}))

if __name__ == "__main__": main()
