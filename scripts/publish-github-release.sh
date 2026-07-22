#!/usr/bin/env bash
set -euo pipefail

repo="${NANFENGJI_GITHUB_REPO:-nanzhufeng/Nanfengji-Android}"
tag="${NANFENGJI_RELEASE_TAG:-v1.0.0}"
project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
apk="${1:-}"

cd "$project_root"

for command_name in gh rg shasum; do
  command -v "$command_name" >/dev/null 2>&1 || {
    echo "缺少命令：$command_name" >&2
    exit 1
  }
done

gh auth status >/dev/null 2>&1 || {
  echo "GitHub CLI 尚未登录。" >&2
  exit 1
}

screenshots=(
  docs/screenshots/home.png
  docs/screenshots/ledger.png
  docs/screenshots/reports.png
  docs/screenshots/settings.png
)

for screenshot in "${screenshots[@]}"; do
  test -s "$screenshot" || {
    echo "缺少 GitHub 当前界面截图：$screenshot" >&2
    exit 1
  }
  rg -Fq "$screenshot" README.md || {
    echo "README 未引用截图：$screenshot" >&2
    exit 1
  }
done

if [[ -z "$apk" ]]; then
  apk="$(find app/build/outputs/apk/nanfeng -maxdepth 1 -type f -name '*_正式版.apk' -print 2>/dev/null | sort | tail -n 1)"
fi

test -n "$apk" && test -s "$apk" || {
  echo "未找到正式 APK。请先完成 Release 构建。" >&2
  exit 1
}

asset_name="$(basename "$apk")"
local_sha="$(shasum -a 256 "$apk" | awk '{print $1}')"
local_size="$(stat -f '%z' "$apk")"

remote_head="$(gh api "repos/$repo/commits/main" --jq '.sha')"
for screenshot in "${screenshots[@]}"; do
  gh api "repos/$repo/contents/$screenshot?ref=main" >/dev/null
done

gh release upload "$tag" "$apk" --repo "$repo" --clobber

download_dir="$(mktemp -d /tmp/nanfengji-release-verify.XXXXXX)"
trap '/usr/bin/trash "$download_dir" >/dev/null 2>&1 || true' EXIT
gh release download "$tag" --repo "$repo" --pattern "$asset_name" --dir "$download_dir" --clobber

remote_sha="$(shasum -a 256 "$download_dir/$asset_name" | awk '{print $1}')"
remote_size="$(stat -f '%z' "$download_dir/$asset_name")"

test "$local_sha" = "$remote_sha" || {
  echo "Release APK SHA-256 不一致。" >&2
  exit 1
}
test "$local_size" = "$remote_size" || {
  echo "Release APK 文件大小不一致。" >&2
  exit 1
}

while IFS= read -r old_asset; do
  [[ -z "$old_asset" || "$old_asset" = "$asset_name" ]] && continue
  gh release delete-asset "$tag" "$old_asset" --repo "$repo" --yes
done < <(gh release view "$tag" --repo "$repo" --json assets --jq '.assets[].name | select(endswith(".apk"))')

printf 'GitHub 发布核验通过\n'
printf '源码 main：%s\n' "$remote_head"
printf 'APK：%s\n' "$asset_name"
printf '大小：%s bytes\n' "$local_size"
printf 'SHA-256：%s\n' "$local_sha"
