#!/usr/bin/env bash
set -euo pipefail

repo="${NANFENGJI_GITHUB_REPO:-nanzhufeng/Nanfengji-Android}"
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

version_name="$(sed -nE 's/^[[:space:]]*versionName = "([^"]+)"/\1/p' app/build.gradle.kts | head -n 1)"
test -n "$version_name" || {
  echo "无法从 app/build.gradle.kts 读取 versionName。" >&2
  exit 1
}
tag="${NANFENGJI_RELEASE_TAG:-v$version_name}"
test "$tag" = "v$version_name" || {
  echo "Release 标签必须与 versionName 对齐：期望 v$version_name，实际 $tag。" >&2
  exit 1
}

branch="$(git branch --show-current)"
test "$branch" = "main" || {
  echo "正式 Release 只能从已合并的 main 发布；当前分支为 $branch。" >&2
  exit 1
}

remote_head="$(gh api "repos/$repo/commits/main" --jq '.sha')"
local_head="$(git rev-parse HEAD)"
test "$local_head" = "$remote_head" || {
  echo "本地 main 与 GitHub main 不一致；请先同步后重新构建。" >&2
  exit 1
}

if gh release view "$tag" --repo "$repo" >/dev/null 2>&1; then
  echo "GitHub 已存在正式 Release $tag；请先升级版本后重新打包，绝不覆盖旧 Release。" >&2
  exit 1
fi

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
  apk="$(find app/build/outputs/apk/nanfeng -maxdepth 1 -type f -name "*_南枫记-Android_v${version_name}_正式版.apk" -print 2>/dev/null | sort | tail -n 1)"
fi

test -n "$apk" && test -s "$apk" || {
  echo "未找到 versionName=$version_name 的正式 APK。请先完成 Release 构建。" >&2
  exit 1
}

local_asset_name="$(basename "$apk")"
release_date="${local_asset_name%%_*}"
asset_name="${NANFENGJI_RELEASE_ASSET_NAME:-${release_date}_Nanfengji-Android_v${version_name}_Release.apk}"

# 正式上传源固定为短、稳定的 ASCII 路径；绝不直接从长工作树或临时目录上传。
staging_dir="${NANFENGJI_RELEASE_STAGING_DIR:-${HOME}/GitHub/Nanfengji-Android}"
mkdir -p "$staging_dir"
upload_path="$staging_dir/$asset_name"
cp "$apk" "$upload_path"
local_sha="$(shasum -a 256 "$upload_path" | awk '{print $1}')"
local_size="$(stat -f '%z' "$upload_path")"

transfer_dir="$(mktemp -d /tmp/nanfengji-release-readback.XXXXXX)"
trap '/usr/bin/trash "$transfer_dir" >/dev/null 2>&1 || true' EXIT

# The local transparent proxy throttles GitHub release uploads over HTTP/2.
# Keep GitHub CLI on HTTP/1.1 for the binary transfer and its read-back.
GODEBUG=http2client=0 gh release create "$tag" "$upload_path" \
  --repo "$repo" \
  --target "$remote_head" \
  --title "南枫记 Android $tag" \
  --notes "南枫记 Android $tag 正式发布。"

download_dir="$transfer_dir/download"
mkdir -p "$download_dir"
GODEBUG=http2client=0 gh release download "$tag" --repo "$repo" --pattern "$asset_name" --dir "$download_dir"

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

release_json="$(gh release view "$tag" --repo "$repo" --json tagName,targetCommitish,isDraft,isPrerelease,assets,url)"
printf '%s' "$release_json" | rg -Fq "\"tagName\":\"$tag\"" || {
  echo "Release 标签回读不一致。" >&2
  exit 1
}
printf '%s' "$release_json" | rg -Fq "\"targetCommitish\":\"$remote_head\"" || {
  echo "Release 目标提交回读不一致。" >&2
  exit 1
}
printf '%s' "$release_json" | rg -Fq '"isDraft":false' || {
  echo "Release 仍为草稿。" >&2
  exit 1
}
printf '%s' "$release_json" | rg -Fq '"isPrerelease":false' || {
  echo "Release 被错误标记为预发布。" >&2
  exit 1
}
printf '%s' "$release_json" | rg -Fq "\"name\":\"$asset_name\"" || {
  echo "Release 资产名回读不一致。" >&2
  exit 1
}

printf 'GitHub 正式发布核验通过\n'
printf '源码 main：%s\n' "$remote_head"
printf 'APK：%s\n' "$asset_name"
printf '大小：%s bytes\n' "$local_size"
printf 'SHA-256：%s\n' "$local_sha"
