#!/usr/bin/env bash
set -euo pipefail

# The local development checkout is a shared workspace whose Git root is above
# ExpenseCaptureSystem/, while the public GitHub repository starts at this
# project's root.  Build the PR from GitHub main and copy only publishable
# source into that clean worktree; never push the shared-workspace history.

repo="${NANFENGJI_GITHUB_REPO:-nanzhufeng/Nanfengji-Android}"
remote="${NANFENGJI_GITHUB_REMOTE:-github-publish}"
base="${NANFENGJI_GITHUB_BASE:-main}"
project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
workspace_root="$(git -C "$project_root" rev-parse --show-toplevel)"

for command_name in git gh rsync sed; do
  command -v "$command_name" >/dev/null 2>&1 || {
    echo "缺少命令：$command_name" >&2
    exit 1
  }
done

gh auth status >/dev/null 2>&1 || {
  echo "GitHub CLI 尚未登录。" >&2
  exit 1
}
git -C "$workspace_root" remote get-url "$remote" >/dev/null 2>&1 || {
  echo "找不到 GitHub remote：$remote" >&2
  exit 1
}

version_name="$(sed -nE 's/^[[:space:]]*versionName = "([^"]+)"/\1/p' "$project_root/app/build.gradle.kts" | head -n 1)"
test -n "$version_name" || {
  echo "无法从 app/build.gradle.kts 读取 versionName。" >&2
  exit 1
}
source_revision="$(git -C "$workspace_root" rev-parse --short HEAD)"
# A squash merge does not preserve the old PR branch's commit ancestry.  Bind
# the default branch to the source checkpoint so the next increment starts
# cleanly from main while re-runs of the same checkpoint still update its PR.
default_branch="codex/nanfengji-v${version_name//./-}-release-$(date +%Y%m%d)-${source_revision}"
branch="${NANFENGJI_GITHUB_BRANCH:-$default_branch}"

git -C "$workspace_root" fetch "$remote" "$base"
base_ref="$remote/$base"
if git -C "$workspace_root" ls-remote --exit-code --heads "$remote" "refs/heads/$branch" >/dev/null 2>&1; then
  git -C "$workspace_root" fetch "$remote" "refs/heads/$branch:refs/remotes/$remote/$branch"
  base_ref="$remote/$branch"
fi

transfer_dir="$(mktemp -d /tmp/nanfengji-github-pr.XXXXXX)"
publish_root="$transfer_dir/repository"
cleanup() {
  git -C "$workspace_root" worktree remove --force "$publish_root" >/dev/null 2>&1 || true
  /usr/bin/trash "$transfer_dir" >/dev/null 2>&1 || true
}
trap cleanup EXIT

git -C "$workspace_root" worktree add --detach "$publish_root" "$base_ref"

# Keep GitHub source and documentation current.  Build outputs, private local
# configuration, and high-volume local QA evidence stay in the workspace; the
# public repository already carries tests, redacted fixtures, and docs instead.
rsync -a --delete \
  --exclude='.git' \
  --exclude='.gradle/' \
  --exclude='.idea/' \
  --exclude='build/' \
  --exclude='**/build/' \
  --exclude='artifacts/' \
  --exclude='verification/' \
  --exclude='local.properties' \
  --exclude='signing.properties' \
  --exclude='*.jks' \
  --exclude='*.keystore' \
  --exclude='*.apk' \
  --exclude='*.aab' \
  "$project_root/" "$publish_root/"

git -C "$publish_root" add --all -- .
if git -C "$publish_root" diff --cached --quiet; then
  echo "GitHub main 已包含当前可发布源码；无需创建 Draft PR。"
  exit 0
fi

if git -C "$publish_root" diff --cached --name-only | rg -q '(^|/)(verification|artifacts)(/|$)|(^|/)(signing\.properties|local\.properties)$|\.(jks|keystore|apk|aab)$'; then
  echo "发布快照意外包含本机验收产物或敏感文件，已停止。" >&2
  exit 1
fi

git -C "$publish_root" diff --cached --shortstat
git -C "$publish_root" commit -m "release: sync nanfengji v${version_name} source"

# HTTP/1.1 avoids opaque HTTP/2 proxy stalls; --progress keeps a large upload
# observable.  This pushes a clean main-based commit, not the workspace history.
GIT_TERMINAL_PROMPT=0 git -C "$publish_root" -c http.version=HTTP/1.1 push --progress "$remote" "HEAD:refs/heads/$branch"

existing_pr="$(gh pr list --repo "$repo" --head "$branch" --state open --json url --jq '.[0].url')"
if [[ -n "$existing_pr" ]]; then
  echo "Draft PR 已更新：$existing_pr"
else
  gh pr create \
    --repo "$repo" \
    --base "$base" \
    --head "$branch" \
    --draft \
    --title "release: 南枫记 Android v${version_name}" \
    --body "从 GitHub main 建立的发布源码候选。发布前须复核过滤范围、敏感配置及源码输入；与已冻结安装包逐项等价后交付原字节。若应用输入改变，重新完成构建、验证和冻结，再创建独立版本 Release。"
fi
