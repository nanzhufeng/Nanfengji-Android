#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'EOF'
Usage: bash install-governance.sh [--replace] [--skip-product-design-context]

Install the Nanzhufeng cross-project App governance assets into ${HOME}/.codex.
Existing different managed files stop the install by default. --replace creates a
timestamped backup before replacing them.
EOF
}

REPLACE=0
SKIP_PRODUCT_DESIGN_CONTEXT=0
while [ "$#" -gt 0 ]; do
  case "$1" in
    --replace) REPLACE=1 ;;
    --skip-product-design-context) SKIP_PRODUCT_DESIGN_CONTEXT=1 ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      usage >&2
      exit 64
      ;;
  esac
  shift
done

for command in bash cmp diff cp date grep mkdir rm; do
  command -v "$command" >/dev/null 2>&1 || {
    echo "Missing required command: $command" >&2
    exit 69
  }
done

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
CODEX_HOME="${CODEX_HOME:-$HOME/.codex}"
GOVERNANCE_SOURCE="$REPO_ROOT"
GOVERNANCE_DESTINATION="$CODEX_HOME/nanzhufeng-app-governance"
SKILL_SOURCE="$SCRIPT_DIR/skill"
SKILL_DESTINATION="$CODEX_HOME/skills/developing-apps-with-governance"
MEMORY_SOURCE="$SCRIPT_DIR/memory-note.md"
MEMORY_DESTINATION="$CODEX_HOME/memories/extensions/ad_hoc/notes/20260715-universal-app-development-governance.md"
PRODUCT_DESIGN_SOURCE="$SCRIPT_DIR/product-design-context.md"
PRODUCT_DESIGN_DESTINATION="$CODEX_HOME/state/plugins/product-design/user-context.md"

require_file() {
  [ -f "$1" ] || {
    echo "Missing required source file: $1" >&2
    exit 66
  }
}

require_directory() {
  [ -d "$1" ] || {
    echo "Missing required source directory: $1" >&2
    exit 66
  }
}

same_content() {
  local source="$1"
  local destination="$2"
  if [ -f "$source" ] && [ -f "$destination" ]; then
    cmp -s "$source" "$destination"
  elif [ -d "$source" ] && [ -d "$destination" ]; then
    diff -qr "$source" "$destination" >/dev/null
  else
    return 1
  fi
}

backup_path=""
backup_existing() {
  local target="$1"
  if [ -z "$backup_path" ]; then
    backup_path="$CODEX_HOME/nanzhufeng-app-governance-backups/$(date -u +%Y%m%dT%H%M%SZ)"
  fi
  local relative="${target#"$CODEX_HOME"/}"
  local destination="$backup_path/$relative"
  mkdir -p "$(dirname "$destination")"
  cp -R "$target" "$destination"
}

install_item() {
  local source="$1"
  local destination="$2"
  if [ -e "$destination" ]; then
    if same_content "$source" "$destination"; then
      return 0
    fi
    if [ "$REPLACE" -ne 1 ]; then
      echo "Conflict: $destination differs from the managed source. Re-run with --replace to back up and update it." >&2
      return 2
    fi
    backup_existing "$destination"
    rm -rf "$destination"
  fi
  mkdir -p "$(dirname "$destination")"
  cp -R "$source" "$destination"
}

require_file "$GOVERNANCE_SOURCE/AGENTS.md"
require_directory "$GOVERNANCE_SOURCE/docs/app-development"
require_directory "$SKILL_SOURCE"
require_file "$SKILL_SOURCE/SKILL.md"
require_file "$SKILL_SOURCE/agents/openai.yaml"
require_file "$MEMORY_SOURCE"
require_file "$PRODUCT_DESIGN_SOURCE"

# 先预检所有会被整体替换的目标，避免冲突时留下半安装状态。
for pair in \
  "$GOVERNANCE_SOURCE/AGENTS.md|$GOVERNANCE_DESTINATION/AGENTS.md" \
  "$GOVERNANCE_SOURCE/docs/app-development|$GOVERNANCE_DESTINATION/docs/app-development" \
  "$SKILL_SOURCE|$SKILL_DESTINATION" \
  "$MEMORY_SOURCE|$MEMORY_DESTINATION"; do
  source="${pair%%|*}"
  destination="${pair#*|}"
  if [ -e "$destination" ] && ! same_content "$source" "$destination" && [ "$REPLACE" -ne 1 ]; then
    echo "Conflict: $destination differs from the managed source. Re-run with --replace to back up and update it." >&2
    exit 2
  fi
done

install_item "$GOVERNANCE_SOURCE/AGENTS.md" "$GOVERNANCE_DESTINATION/AGENTS.md"
install_item "$GOVERNANCE_SOURCE/docs/app-development" "$GOVERNANCE_DESTINATION/docs/app-development"
install_item "$SKILL_SOURCE" "$SKILL_DESTINATION"
install_item "$MEMORY_SOURCE" "$MEMORY_DESTINATION"

if [ "$SKIP_PRODUCT_DESIGN_CONTEXT" -ne 1 ]; then
  mkdir -p "$(dirname "$PRODUCT_DESIGN_DESTINATION")"
  touch "$PRODUCT_DESIGN_DESTINATION"
  if ! grep -Fqx '# Cross-project App Design Governance' "$PRODUCT_DESIGN_DESTINATION"; then
    printf '\n' >> "$PRODUCT_DESIGN_DESTINATION"
    cat "$PRODUCT_DESIGN_SOURCE" >> "$PRODUCT_DESIGN_DESTINATION"
  fi
fi

same_content "$GOVERNANCE_SOURCE/AGENTS.md" "$GOVERNANCE_DESTINATION/AGENTS.md" || exit 70
same_content "$GOVERNANCE_SOURCE/docs/app-development" "$GOVERNANCE_DESTINATION/docs/app-development" || exit 70
same_content "$SKILL_SOURCE" "$SKILL_DESTINATION" || exit 70
same_content "$MEMORY_SOURCE" "$MEMORY_DESTINATION" || exit 70
if [ "$SKIP_PRODUCT_DESIGN_CONTEXT" -ne 1 ]; then
  [ "$(grep -Fxc '# Cross-project App Design Governance' "$PRODUCT_DESIGN_DESTINATION")" -eq 1 ] || exit 70
fi

echo "Installed Nanzhufeng App governance into $CODEX_HOME"
if [ -n "$backup_path" ]; then
  echo "Backup created at $backup_path"
fi
