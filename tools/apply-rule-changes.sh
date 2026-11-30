#!/usr/bin/env bash
# Applies the WO-12 rule library changes (rules.yml) to a running BSS data setup server through the rule library API
# (decision W-1, option a). For each listed rule: one Admin writes a new version with the rules.yml definition, a second,
# different Admin approves it (FR-42). Re-runnable: a rule whose live version already matches is skipped, and a draft
# left by an earlier run that matches is approved. A draft that does not match is reported and left alone.
#
# Usage:
#   tools/apply-rule-changes.sh [--base URL] [--author USER] [--approver USER] [--dry-run]
# Defaults: --base http://localhost:8080/api-bs-hw-bss-datasetup  --author rule-admin-1  --approver rule-admin-2
# Local and test profiles only: the caller is identified by the X-User-Id and X-User-Role headers.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
rules="$here/../apps/api-bs-hw-bss-datasetup/src/main/resources/validation/rules.yml"
exec python -I - "$rules" "$@" <<'PY'
import argparse, json, re, sys, urllib.error, urllib.request

# Rules changed by WO-12 (design "Benefit types, carriers and plan mapping" sections 9.1 and 9.2), plus the
# FND-01 and FND-02 fix hints that now name Phase 02 "Benefit types and carriers" (decision D-29), and the RUL-03 and
# BUN-03 fix hints that name the grouped Phase 04 screens (decision D-31; COH-02's hint changed with it).
RULE_IDS = ["FND-01", "FND-02", "FND-07", "BPL-05", "PLN-03", "FND-05", "NAM-01", "REG-01", "BAS-01", "COH-02", "RUL-01", "RUL-02", "RUL-04",
            "BUN-02", "NAI-01", "DIS-03", "DAT-03", "REC-02", "REC-03", "RUL-03", "BUN-03"]
FIELDS = ["title", "fix", "severity", "stages", "sql"]

def parse_rules(path):
    """The rules.yml layout only: '- id:' items, 'key: value' scalars, 'stages: [..]' lists and 'sql: |' blocks."""
    rules, rule, block = {}, None, None
    for line in open(path, encoding="utf-8").read().splitlines():
        if block is not None:
            if line.startswith("    ") or not line.strip():
                block.append(line[4:])
                continue
            rule["sql"] = "\n".join(block).strip() + "\n"
            block = None
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        m = re.match(r"^(- |  )(\w+): ?(.*)$", line)
        if not m:
            raise SystemExit("rules.yml: cannot read line: " + line)
        key, value = m.group(2), m.group(3)
        if m.group(1) == "- ":
            rule = {}
            rules[value] = rule
        if key == "stages":
            rule[key] = [s.strip() for s in value.strip("[]").split(",")]
        elif value == "|":
            block = []
        else:
            rule[key] = value
    if block is not None:
        rule["sql"] = "\n".join(block).strip() + "\n"
    return rules

def norm(rule):
    return {"title": rule.get("title"), "fix": rule.get("fix"), "severity": rule.get("severity"),
            "stages": sorted(rule.get("stages") or []),
            "sql": " ".join(rule["sql"].split()) if rule.get("sql") else None}

def call(base, method, path, user, body=None):
    req = urllib.request.Request(base + path, method=method, data=None if body is None else json.dumps(body).encode("utf-8"),
                                 headers={"X-User-Id": user, "X-User-Role": "ADMIN", "Content-Type": "application/json",
                                          "Accept": "application/json"})
    try:
        with urllib.request.urlopen(req) as r:
            return r.status, json.loads(r.read() or b"null")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"null")

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("rules")
    ap.add_argument("--base", default="http://localhost:8080/api-bs-hw-bss-datasetup")
    ap.add_argument("--author", default="rule-admin-1")
    ap.add_argument("--approver", default="rule-admin-2")
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()
    if a.author.lower() == a.approver.lower():
        raise SystemExit("The approver must be a different Admin from the author (FR-42)")
    wanted = parse_rules(a.rules)
    failures = 0
    for rule_id in RULE_IDS:
        target = norm(wanted[rule_id])
        status, view = call(a.base, "GET", "/v1/validation-rules/" + rule_id, a.author)
        if status != 200:
            print(f"{rule_id}: cannot read ({status}) {view}"); failures += 1; continue
        newest = view["rule"]
        if newest["kind"] != "SQL":
            target["sql"] = None
        if newest["status"] == "APPROVED" and norm(newest) == target:
            print(f"{rule_id}: already up to date (version {newest['version']})"); continue
        if newest["status"] == "DRAFT" and norm(newest) != target:
            print(f"{rule_id}: version {newest['version']} is a draft with other content; resolve it in the rule library"); failures += 1; continue
        if a.dry_run:
            print(f"{rule_id}: would change " + ", ".join(f for f in FIELDS if norm(newest)[f] != target[f])); continue
        if newest["status"] != "DRAFT":
            body = {f: wanted[rule_id].get(f) for f in FIELDS if norm(newest)[f] != target[f]}
            status, written = call(a.base, "PATCH", "/v1/validation-rules/" + rule_id, a.author, body)
            if status != 200:
                print(f"{rule_id}: new version refused ({status}) {written}"); failures += 1; continue
            print(f"{rule_id}: version {written['version']} written by {a.author} ({', '.join(body)})")
        status, approved = call(a.base, "PATCH", "/v1/validation-rules/" + rule_id, a.approver, {"status": "APPROVED"})
        if status != 200:
            print(f"{rule_id}: approval refused ({status}) {approved}"); failures += 1; continue
        print(f"{rule_id}: version {approved['version']} approved by {a.approver}")
    sys.exit(1 if failures else 0)

main()
PY
