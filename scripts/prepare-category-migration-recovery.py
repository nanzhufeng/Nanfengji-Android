#!/usr/bin/env python3
"""Prepare a category-only recovery plan from preserved facts; never writes a device or runs a classifier."""
import argparse
import collections
import hashlib
import json
import os
import struct
import zipfile
from pathlib import Path

ALIASES = {"FOOD": {"早餐": "早中晚餐", "正餐": "早中晚餐", "饮料咖啡": "烟酒茶", "外卖聚餐": "外卖"},
           "TRANSPORT": {"加油停车": "充电加油停车"},
           "MEMBERSHIP": {"AI 工具会员": "AI", "数字平台会员": "其他会员"}}
INCIDENT_FOOD_ALIASES = dict(ALIASES["FOOD"])
ALIASES["FOOD"]["饮料"] = "烟酒茶"
FOOD = ["外卖", "烟酒茶", "零食水果", "早中晚餐"]

def canonical(l1, l2):
    return ALIASES.get(l1, {}).get(l2, l2)

def identity(row):
    bits = lambda value: struct.pack(">d", float(value or 0)).hex()
    boolean = lambda value: "true" if value else "false"
    record_id = int(str(row["id"]).removeprefix("expense:"))
    facts = [str(record_id), bits(row["amount"]), bits(row.get("refundAmount", 0)), str(row["timestamp"]),
             row["region"], row["currencyCode"], row["source"], row["eventType"], boolean(row["includedInSpending"]),
             row["merchant"], row["normalizedMerchant"], row["rawText"], row["accountName"], row.get("userRemark") or "",
             str(row["createdAt"]), boolean(row["userCorrected"])]
    digest = hashlib.sha256()
    for value in facts:
        encoded = value.encode("utf-8"); digest.update((str(len(encoded)) + ":").encode()); digest.update(encoded)
    return digest.hexdigest()

def incident_transform(value, directory):
    # Replay only the exact faulty 2026-10-10 name UPDATE sequence, not any classification rule.
    for slot, name in enumerate(FOOD):
        target = directory.get(f"l2:FOOD:default:{slot}", name)
        sources = {name} | {old for old, new in INCIDENT_FOOD_ALIASES.items() if new == name}
        if value in sources and value != target: value = target
    return value

def prepare(old, current, corrections, directory_rows, cutoff, confirmed_drafts=(), legacy_corrections=(), repair_records=()):
    directory = {r["key"]: r["name"] for r in directory_rows if r["level"] == 2 and r["l1"] == "FOOD"}
    layout_proven = all(f"l2:FOOD:default:{i}" in directory for i in range(5)) and all(
        r["updatedAt"] <= cutoff for r in directory_rows if r["level"] == 2 and r["l1"] == "FOOD" and r.get("builtIn", True))
    # Require the actual published directory, not a visually ordered or changed directory.
    layout_proven &= [directory.get(f"l2:FOOD:default:{i}") for i in range(5)] == ["早中晚餐", "正餐", "烟酒茶", "零食水果", "外卖"]
    inverse = collections.defaultdict(set)
    if layout_proven:
        for name in FOOD: inverse[incident_transform(name, directory)].add(name)
    latest = {}
    for event in corrections:
        rid = event.get("expenseId")
        if rid is None or event["createdAt"] > cutoff: continue
        rank = (event["revision"], event["createdAt"], event["id"])
        if rid not in latest or rank > latest[rid][0]: latest[rid] = (rank, event)
    legacy = {}
    for event in legacy_corrections:
        rid = event["expenseId"]
        if event["createdAt"] <= cutoff and (rid not in legacy or event["createdAt"] > legacy[rid]["createdAt"]):
            legacy[rid] = event
    repaired = collections.defaultdict(list)
    for record in repair_records:
        repaired[record["expenseId"]].append(record)
    confirmed = {}
    for draft in confirmed_drafts:
        if draft["confirmedAt"] <= cutoff:
            rid = draft["expenseId"]
            if rid not in confirmed or draft["confirmedAt"] > confirmed[rid]["confirmedAt"]: confirmed[rid] = draft
    custom_names = {(r["l1"], r["name"]) for r in directory_rows
                    if r["level"] == 2 and r.get("builtIn") is False}
    def normalized(l1, l2):
        return l2 if (l1, l2) in custom_names else canonical(l1, l2)
    patches = []; stats = collections.Counter(); sources = collections.Counter(); transitions = collections.Counter()
    for row in current:
        rid = row["id"]; current_choice = (row["l1"], row["l2"])
        renamed = normalized(row["l1"], row["l2"])
        if renamed != row["l2"]:
            patches.append({"expenseId": rid, "expectedL1": row["l1"], "expectedL2": row["l2"],
                            "restoredL1": row["l1"], "restoredL2": renamed,
                            "updatedAt": row["updatedAt"], "identity": row["identity"]})
            sources["explicit-retired-label-merge"] += 1
            transitions["/".join(current_choice) + " → " + row["l1"] + "/" + renamed] += 1
            continue
        if rid in repaired:
            verified = any(r["l1"] == row["l1"] and r["restoredL2"] == row["l2"] and
                           r["identity"] == row["identity"] and r["updatedAt"] == row["updatedAt"] for r in repaired[rid])
            stats["already_verified_repair" if verified else "preserved_changed_after_repair"] += 1
            continue
        if row["createdAt"] > cutoff or row["updatedAt"] > cutoff:
            stats["preserved_new_or_later_edited"] += 1; continue
        proof = None
        previous = old.get(rid)
        if previous and previous["l1Category"] == row["l1"] and previous["updatedAt"] == row["updatedAt"] and identity(previous) == row["identity"]:
            proof = (previous["l1Category"], normalized(previous["l1Category"], previous["l2Category"]), "unchanged-published-record")
        legacy_event = legacy.get(rid)
        if legacy_event and row["createdAt"] <= legacy_event["createdAt"] and row["updatedAt"] <= legacy_event["createdAt"] and legacy_event["correctedL1"] == row["l1"]:
            proof = (legacy_event["correctedL1"], normalized(legacy_event["correctedL1"], legacy_event["correctedL2"]), "legacy-saved-correction")
        draft = confirmed.get(rid)
        if draft and draft["l1"] == row["l1"] and 0 <= draft["confirmedAt"] - row["createdAt"] <= 10_000 and row["updatedAt"] <= draft["confirmedAt"]:
            proof = (draft["l1"], normalized(draft["l1"], draft["l2"]), "confirmed-saved-draft")
        event = latest.get(rid, (None, None))[1]
        if event and row["createdAt"] <= event["createdAt"] and row["updatedAt"] <= event["createdAt"] and event["correctedL1"] == row["l1"]:
            proof = (event["correctedL1"], normalized(event["correctedL1"], event["correctedL2"]), "saved-correction")
        if proof is None and layout_proven and row["l1"] == "FOOD" and len(inverse[row["l2"]]) == 1:
            proof = ("FOOD", next(iter(inverse[row["l2"]])), "unambiguous-incident-inverse")
        if proof is None:
            stats["unresolved_merged_food" if row["l1"] == "FOOD" and row["l2"] in {"零食水果", "烟酒茶"} else "untouched_other"] += 1
            continue
        target = proof[:2]
        if target == current_choice: stats["already_correct"] += 1; continue
        if row["l1"] != "FOOD":
            # This incident's proven corrupt slot layout is FOOD. Do not undo any unrelated renames.
            stats["preserved_unexplained_difference"] += 1; continue
        if not layout_proven or incident_transform(target[1], directory) != row["l2"]:
            stats["preserved_unexplained_difference"] += 1; continue
        patches.append({"expenseId": rid, "expectedL1": row["l1"], "expectedL2": row["l2"],
                        "restoredL1": target[0], "restoredL2": target[1], "updatedAt": row["updatedAt"], "identity": row["identity"]})
        sources[proof[2]] += 1; transitions["/".join(current_choice) + " → " + "/".join(target)] += 1
    summary = {"current_rows": len(current), "patches": len(patches), "layout_proven": layout_proven,
               "preserved": dict(stats), "evidence_sources": dict(sources), "transitions": dict(transitions)}
    assert len(patches) + sum(stats.values()) == len(current)
    return patches, summary

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--published-backup", type=Path, required=True)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--incident-cutoff", type=int, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--initial-incident-read", action="store_true", help="Only for the immutable read captured before the first repair; never for a repaired ledger")
    args = parser.parse_args()
    with zipfile.ZipFile(args.published_backup) as archive:
        info = archive.getinfo("data/expenses.jsonl"); assert info.file_size <= 64 * 1024 * 1024
        original = [json.loads(x) for x in archive.read(info).decode().splitlines() if x.strip()]
    old = {int(r["id"].removeprefix("expense:")): r for r in original}; assert len(old) == len(original)
    assert args.evidence.stat().st_size <= 25 * 1024 * 1024
    evidence = [json.loads(line) for line in args.evidence.read_text().splitlines() if line.startswith('{"')]
    headers = [r for r in evidence if r["kind"] == "header"]; assert len(headers) == 1
    header = headers[0]
    assert "repairRows" in header or args.initial_incident_read, "Evidence lacks repair history; do not infer from a ledger that may already be repaired"
    repairs = [r for r in evidence if r["kind"] == "repairRecord"]
    legacy = [r for r in evidence if r["kind"] == "legacyCorrection"]
    assert len(repairs) == header.get("repairRows", 0) and len(legacy) == header.get("legacyCorrectionRows", 0)
    current = [r for r in evidence if r["kind"] == "ledger"]
    corrections = [r for r in evidence if r["kind"] == "correction"]
    directory = [r for r in evidence if r["kind"] == "directory"]
    confirmed_drafts = [r for r in evidence if r["kind"] == "confirmedDraft"]
    assert len(confirmed_drafts) == header.get("confirmedDraftRows", 0)
    assert len(current) == header["ledgerRows"] and len({r["id"] for r in current}) == len(current)
    assert len(corrections) == header["correctionRows"] and len(directory) == header["directoryRows"]
    patches, summary = prepare(old, current, corrections, directory, args.incident_cutoff, confirmed_drafts, legacy, repairs)
    plan = {"incidentCutoff": args.incident_cutoff, "summary": summary, "patches": sorted(patches, key=lambda p: p["expenseId"])}
    encoded = json.dumps(plan, ensure_ascii=False, indent=2).encode()
    fd = os.open(args.output, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "wb") as output: output.write(encoded)
    print(json.dumps(summary, ensure_ascii=False))

if __name__ == "__main__": main()
