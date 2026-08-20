#!/usr/bin/env bash
set -euo pipefail

repo="${NANFENGJI_GITHUB_REPO:-nanzhufeng/Nanfengji-Android}"
tag="${NANFENGJI_RELEASE_TAG:-v1.0.1}"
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

run_with_retry() {
  local attempt=1
  local max_attempts=4
  local delay_seconds=2
  while ! "$@"; do
    if (( attempt >= max_attempts )); then
      return 1
    fi
    echo "GitHub 请求暂时失败，准备第 $((attempt + 1)) 次尝试。" >&2
    sleep "$delay_seconds"
    attempt=$((attempt + 1))
    delay_seconds=$((delay_seconds * 2))
  done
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

local_asset_name="$(basename "$apk")"
release_date="${local_asset_name%%_*}"
asset_name="${NANFENGJI_RELEASE_ASSET_NAME:-${release_date}_Nanfengji-Android_v1.0.1_Release.apk}"
local_sha="$(shasum -a 256 "$apk" | awk '{print $1}')"
local_size="$(stat -f '%z' "$apk")"

transfer_dir="$(mktemp -d /tmp/nfrel.XXXXXX)"
trap '/usr/bin/trash "$transfer_dir" >/dev/null 2>&1 || true' EXIT
upload_path="$transfer_dir/app.apk"
cp "$apk" "$upload_path"

remote_head="$(run_with_retry gh api "repos/$repo/commits/main" --jq '.sha')"
for screenshot in "${screenshots[@]}"; do
  run_with_retry gh api "repos/$repo/contents/$screenshot?ref=main" >/dev/null
done

while IFS= read -r existing_asset_id; do
  [[ -z "$existing_asset_id" ]] && continue
  gh api --method DELETE "repos/$repo/releases/assets/$existing_asset_id" >/dev/null
done < <(gh api "repos/$repo/releases/tags/$tag" --jq ".assets[] | select(.name == \"$asset_name\" or .name == \"app.apk\") | .id")

gh release upload "$tag" "$upload_path" --repo "$repo" --clobber
uploaded_asset_id="$(gh api "repos/$repo/releases/tags/$tag" --jq '.assets[] | select(.name == "app.apk") | .id')"
test -n "$uploaded_asset_id" || {
  echo "GitHub 未返回临时 APK 资产。" >&2
  exit 1
}
gh api --method PATCH "repos/$repo/releases/assets/$uploaded_asset_id" -f name="$asset_name" >/dev/null

download_dir="$transfer_dir/download"
mkdir -p "$download_dir"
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
done < <(gh release view "$tag" --repo "$repo" --json assets --jq '.assets[].name')

run_with_retry gh api --method PATCH "repos/$repo/git/refs/tags/$tag" -f sha="$remote_head" -F force=true >/dev/null
remote_tag_head="$(run_with_retry gh api "repos/$repo/git/ref/tags/$tag" --jq '.object.sha')"
test "$remote_head" = "$remote_tag_head" || {
  echo "Release 标签未与 main 对齐。" >&2
  exit 1
}

printf 'GitHub 发布核验通过\n'
printf '源码 main：%s\n' "$remote_head"
printf 'APK：%s\n' "$asset_name"
printf '大小：%s bytes\n' "$local_size"
printf 'SHA-256：%s\n' "$local_sha"
printf '标签：%s\n' "$remote_tag_head"
