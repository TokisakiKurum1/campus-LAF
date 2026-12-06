#!/usr/bin/env bash
# =====================================================================
# 数据库备份脚本（Git Bash / WSL / macOS / Linux 通用）
# ---------------------------------------------------------------------
# 用法（在仓库根目录或任意位置都行）：
#   bash scripts/backup.sh
#   bash scripts/backup.sh campus_laf_test
#
# 行为：
#   1) 读取仓库根目录的 .env（若存在）作为连接参数，读不到就用默认值；
#   2) 用 mysqldump 导出整个库到 backups/campus_laf_yyyyMMdd_HHmmss.sql；
#   3) 备份文件在 .gitignore 里（backups/），不会被提交。
# =====================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="${ROOT}/backups"

# 读 .env：只取 KEY=VALUE 行，不覆盖已存在的环境变量
if [[ -f "${ROOT}/.env" ]]; then
  while IFS='=' read -r key value; do
    [[ "${key}" =~ ^[[:space:]]*# ]] && continue
    [[ -z "${key// }" ]] && continue
    key="$(echo "${key}" | tr -d '[:space:]')"
    value="$(echo "${value}" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' -e 's/^"//' -e 's/"$//' -e "s/^'//" -e "s/'$//")"
    if [[ -z "${!key:-}" ]]; then export "${key}=${value}"; fi
  done < "${ROOT}/.env"
fi

DB_NAME="${1:-${DB_NAME:-campus_laf}}"
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-3306}"
DB_USERNAME="${DB_USERNAME:-root}"
DB_PASSWORD="${DB_PASSWORD:-}"

command -v mysqldump >/dev/null 2>&1 || {
  echo "未找到 mysqldump：请安装 MySQL 客户端并把它加入 PATH" >&2
  exit 1
}

mkdir -p "${OUT_DIR}"
STAMP="$(date +%Y%m%d_%H%M%S)"
OUT_FILE="${OUT_DIR}/${DB_NAME}_${STAMP}.sql"

MYSQL_PWD="${DB_PASSWORD}" mysqldump \
  -h"${DB_HOST}" -P"${DB_PORT}" -u"${DB_USERNAME}" \
  --single-transaction --quick --skip-lock-tables \
  --default-character-set=utf8mb4 --routines --events \
  --databases "${DB_NAME}" > "${OUT_FILE}"

SIZE="$(du -h "${OUT_FILE}" | cut -f1)"
echo "[backup] 已备份 ${DB_NAME} -> ${OUT_FILE} (${SIZE})"
echo "[backup] 回滚示例：mysql -u${DB_USERNAME} -p < \"${OUT_FILE}\""
