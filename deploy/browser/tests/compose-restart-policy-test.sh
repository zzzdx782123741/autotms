#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
config_file="$(mktemp)"
trap 'rm -f "${config_file}"' EXIT

docker compose --project-directory "${project_dir}" config --format json > "${config_file}"

python3 - "${config_file}" <<'PY'
import json
import sys

with open(sys.argv[1], encoding="utf-8") as source:
    config = json.load(source)

restart_policy = config["services"]["tms-browser"].get("restart")
if restart_policy != "unless-stopped":
    raise SystemExit(
        f"tms-browser 必须使用 restart=unless-stopped，实际为 {restart_policy!r}"
    )

print("PASS：Compose 会在浏览器基础进程失败后重启容器。")
PY
