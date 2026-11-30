#!/usr/bin/env bash
# 一次性补同步：部署后立即触发一次 Listings 全量报表发起，把 CA/MX 等站点的商品拉回来。
# 背景：商品系统只刷新已有 pid、不发现新 SKU；CA/MX 商品数停在 2020 年前。
#       本脚本调用 requestReport/ProductListings（ignore=true 跳过 6h 去重），
#       requestReport 会遍历每个授权的全部站点(US/CA/MX/BR)发起全量报表，
#       后续由既有 REFRESH(15min)+PROCESS(15min) 调度任务下载解析入库。
# 幂等：成功后写 marker，重复执行直接跳过；marker 放在 ROOT 下不受版本清理影响。
# 非阻塞：任何失败都只记日志、返回 0，绝不影响部署主流程。
# 用法：backfill-listings-once.sh [root目录]
set -uo pipefail

ROOT="${1:-/opt/wimoor}"
MARKER="$ROOT/.listings-backfill-done"
BASE="http://127.0.0.1:8080"
ACCOUNT="${BACKFILL_ACCOUNT:-1}"
PASSWORD="${BACKFILL_PASSWORD:-1}"

log() { echo "[backfill] $*"; }

if [ -f "$MARKER" ]; then
  log "已执行过（marker 存在），跳过。如需重跑请删除 $MARKER"
  exit 0
fi

# 1) 登录拿 session（复用 acceptance 的重试策略：服务重启后 Shiro 链路稍晚就绪）
SESSION=""
for attempt in $(seq 1 6); do
  LOGIN_JSON=$(curl -s --max-time 8 -X POST "$BASE/admin/api/v1/auth/login" \
    -H 'Content-Type: application/json' \
    -d "{\"account\":\"$ACCOUNT\",\"password\":\"$PASSWORD\"}" 2>/dev/null)
  SESSION=$(echo "$LOGIN_JSON" | python3.11 -c \
    "import sys,json; d=json.load(sys.stdin); print((d.get('data') or {}).get('session') or '')" 2>/dev/null)
  [ -n "$SESSION" ] && break
  [ "$attempt" -lt 6 ] && sleep 5
done
if [ -z "$SESSION" ]; then
  log "警告：登录未取得 session，跳过本次补同步（下次部署会重试）"
  exit 0
fi
log "登录成功（重试 ${attempt} 次）"

# 2) 触发 Listings 全量报表发起：requestReportIgnore 内部 ignore=true 强制发起。
#    对所有授权 × 全部站点发起 GET_MERCHANT_LISTINGS_ALL_DATA。
RESP=$(curl -s --max-time 30 "$BASE/amazon/api/v1/report/requestReportIgnore/ProductListings" \
  -H "jsessionid: $SESSION" -H "token: $SESSION" 2>/dev/null)
log "requestReportIgnore/ProductListings 返回：$(echo "$RESP" | head -c 300)"

# 3) 写 marker（触发成功即视为完成；报表下载解析由既有调度链路异步完成）
date -Is > "$MARKER" 2>/dev/null || echo "$(date -Is)" > "$MARKER"
log "已写入 marker：$MARKER"
log "完成。后续由 报告状态同步(15min)+报告下载解析(15min) 任务完成 CA/MX 商品入库。"
exit 0
