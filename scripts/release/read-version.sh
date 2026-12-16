#!/usr/bin/env bash
set -euo pipefail

: "${SELECTED_REF:?SELECTED_REF is required}"
: "${DEFAULT_BRANCH:?DEFAULT_BRANCH is required}"
: "${GITHUB_OUTPUT:?GITHUB_OUTPUT is required}"

# 手动发布只允许从仓库默认分支执行。
if [[ "${SELECTED_REF}" != "${DEFAULT_BRANCH}" ]]; then
  echo "::error::Release 只能从默认分支 ${DEFAULT_BRANCH} 运行，当前为 ${SELECTED_REF}" >&2
  exit 1
fi

# 从 app/build.gradle.kts 读取 versionName。
version="$(grep -oP 'versionName\s*=\s*"\K[^"]+' app/build.gradle.kts | head -n 1 || true)"

if [[ ! "${version}" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ ]]; then
  echo "::error::app/build.gradle.kts 中的 versionName 必须符合 SemVer 格式（当前: '${version}'）" >&2
  exit 1
fi

release_tag="v${version}"

{
  echo "version_name=${version}"
  echo "release_tag=${release_tag}"
} >> "${GITHUB_OUTPUT}"

echo "Release version: ${version} (tag: ${release_tag})"
