#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
INSTALLER="$ROOT_DIR/tools/macos-codex-governance/install-governance.sh"
TEST_ROOT="$(mktemp -d "${TMPDIR:-/tmp}/nanzhufeng-codex-governance.XXXXXX")"
TEST_HOME="$TEST_ROOT/home"

cleanup() {
  rm -rf "$TEST_ROOT"
}
trap cleanup EXIT

fail() {
  echo "FAIL: $*" >&2
  exit 1
}

assert_file() {
  [ -f "$1" ] || fail "missing file: $1"
}

assert_same() {
  cmp -s "$1" "$2" || fail "files differ: $1 <> $2"
}

run_installer() {
  HOME="$TEST_HOME" bash "$INSTALLER" "$@"
}

mkdir -p "$TEST_HOME"

# 首次安装必须部署全部治理资产。
run_installer
GOVERNANCE_HOME="$TEST_HOME/.codex/nanzhufeng-app-governance"
SKILL_HOME="$TEST_HOME/.codex/skills/developing-apps-with-governance"
MEMORY_NOTE="$TEST_HOME/.codex/memories/extensions/ad_hoc/notes/20260715-universal-app-development-governance.md"
PRODUCT_CONTEXT="$TEST_HOME/.codex/state/plugins/product-design/user-context.md"

assert_file "$GOVERNANCE_HOME/AGENTS.md"
assert_file "$GOVERNANCE_HOME/docs/app-development/architecture-baseline.md"
assert_file "$GOVERNANCE_HOME/docs/app-development/incremental-governance-p1-p6.md"
assert_file "$GOVERNANCE_HOME/docs/app-development/architecture-governance-sop.md"
assert_file "$GOVERNANCE_HOME/docs/app-development/documentation-standard.md"
assert_file "$GOVERNANCE_HOME/docs/app-development/project-doc-template.md"
assert_file "$SKILL_HOME/SKILL.md"
assert_file "$SKILL_HOME/agents/openai.yaml"
assert_file "$MEMORY_NOTE"
assert_file "$PRODUCT_CONTEXT"
assert_same "$ROOT_DIR/AGENTS.md" "$GOVERNANCE_HOME/AGENTS.md"
assert_same "$ROOT_DIR/docs/app-development/architecture-baseline.md" "$GOVERNANCE_HOME/docs/app-development/architecture-baseline.md"

# 重复安装必须无副作用，尤其不能重复追加 Product Design 片段。
run_installer
[ "$(grep -Fxc '# Cross-project App Design Governance' "$PRODUCT_CONTEXT")" -eq 1 ] || fail "Product Design fragment duplicated"

# 已安装内容被本机改动后，默认不允许静默覆盖。
printf '\nlocal conflict\n' >> "$GOVERNANCE_HOME/AGENTS.md"
if run_installer >/dev/null 2>&1; then
  fail "installer overwrote a conflict without --replace"
fi

# 明确 --replace 才能备份并恢复受管资料。
run_installer --replace
assert_same "$ROOT_DIR/AGENTS.md" "$GOVERNANCE_HOME/AGENTS.md"
find "$TEST_HOME/.codex/nanzhufeng-app-governance-backups" -type f -name AGENTS.md | grep -q . || fail "missing replacement backup"

# 跳过 Product Design 时不得新建上下文文件。
SKIP_HOME="$TEST_ROOT/skip-home"
mkdir -p "$SKIP_HOME"
HOME="$SKIP_HOME" bash "$INSTALLER" --skip-product-design-context
[ ! -e "$SKIP_HOME/.codex/state/plugins/product-design/user-context.md" ] || fail "skip flag still wrote Product Design context"

echo "PASS: Mac Codex governance installer"
