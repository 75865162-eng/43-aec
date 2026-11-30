#!/usr/bin/env bash
# CI 增量构建助手：根据 change-tier 的 tier/services 决定编译范围，并在编译后汇总产物。
# 设计：缓存复用未变更模块 jar，只重编受影响模块；产物始终是完整 10-jar 包，
#       保证原子版本目录 + SHA256 全量校验 + 回滚链路不被破坏。rsync --checksum 负责只传变化字节。
#
# 用法：
#   jar-scope.sh plan  <tier> <services_csv> <cached_jar_count>
#       -> 输出 KEY=VALUE 行（mode=full|partial|reuse, pl=...），供 GITHUB_OUTPUT 追加
#   jar-scope.sh copy  <mode> <services_csv>
#       -> 从各模块 target 复制受影响 jar 到 artifacts/jars，并校验总数=10
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# service -> "maven -pl 路径|产物文件名"  (产物路径相对 ROOT)
svc_info() {
  case "$1" in
    gateway)    echo "wimoor-gateway|wimoor/wimoor-gateway/target/wimoor-gateway.jar|wimoor-gateway.jar" ;;
    admin)      echo "wimoor-admin/admin-boot|wimoor/wimoor-admin/admin-boot/target/admin-boot.jar|admin-boot.jar" ;;
    erp)        echo "wimoor-erp/erp-boot|wimoor/wimoor-erp/erp-boot/target/erp-boot.jar|erp-boot.jar" ;;
    amazon)     echo "wimoor-amazon/amazon-boot|wimoor/wimoor-amazon/amazon-boot/target/amazon-boot.jar|amazon-boot.jar" ;;
    amazon-adv) echo "wimoor-amazon-adv/amazon-adv-boot|wimoor/wimoor-amazon-adv/amazon-adv-boot/target/amazon-adv-boot.jar|amazon-adv-boot.jar" ;;
    finance)    echo "wimoor-finance|wimoor/wimoor-finance/target/wimoor-finance.jar|wimoor-finance.jar" ;;
    data)       echo "wimoor-data|wimoor/wimoor-data/target/wimoor-data.jar|wimoor-data.jar" ;;
    gen)        echo "wimoor-gen|wimoor/wimoor-gen/target/wimoor-gen.jar|wimoor-gen.jar" ;;
    quote)      echo "wimoor-quote/quote-boot|wimoor/wimoor-quote/quote-boot/target/quote-boot.jar|quote-boot.jar" ;;
    ai)         echo "wimoor-ai|wimoor/wimoor-ai/target/wimoor-ai-2.0.0.jar|wimoor-ai.jar" ;;
    *)          return 1 ;;
  esac
}

ALL_SVCS="gateway admin erp amazon amazon-adv finance data gen quote ai"

cmd_plan() {
  local tier="${1:-full}" services="${2:-}" cached="${3:-0}"
  # 缓存不足 10 个（首次/过期/损坏）→ 必须全量，杜绝半包
  if [ "$cached" -lt 10 ] 2>/dev/null; then
    echo "mode=full"; echo "pl="; return 0
  fi
  case "$tier" in
    ui)
      echo "mode=reuse"; echo "pl="
      ;;
    svc)
      local pl="" s info
      local arr=(); IFS=',' read -r -a arr <<< "$services"
      for s in "${arr[@]}"; do
        [ -z "$s" ] && continue
        info=$(svc_info "$s") || { echo "mode=full"; echo "pl="; return 0; }
        pl="${pl:+${pl},}${info%%|*}"
      done
      if [ -z "$pl" ]; then echo "mode=full"; echo "pl="; else echo "mode=partial"; echo "pl=$pl"; fi
      ;;
    *)
      echo "mode=full"; echo "pl="
      ;;
  esac
}

cmd_copy() {
  local mode="${1:-full}" services="${2:-}" s info src dst
  cd "$ROOT" || exit 1
  mkdir -p artifacts/jars
  local arr=()
  if [ "$mode" = "partial" ]; then
    IFS=',' read -r -a arr <<< "$services"
  else
    arr=($ALL_SVCS)
  fi
  if [ "$mode" = "reuse" ]; then
    echo "[copy] 复用缓存 jar，跳过复制"
  else
    for s in "${arr[@]}"; do
      [ -z "$s" ] && continue
      info=$(svc_info "$s") || { echo "未知服务: $s" >&2; exit 1; }
      src=$(echo "$info" | cut -d'|' -f2)
      dst=$(echo "$info" | cut -d'|' -f3)
      [ -f "$src" ] || { echo "缺少产物: $src" >&2; exit 1; }
      cp "$src" "artifacts/jars/$dst"
      echo "[copy] $(basename "$src") -> artifacts/jars/$dst"
    done
  fi
  local count; count=$(find artifacts/jars -name '*.jar' | wc -l)
  if [ "$count" -ne 10 ]; then
    echo "jar 数量 $count != 10，产物不完整" >&2
    ls -lh artifacts/jars/ >&2
    exit 1
  fi
  echo "[copy] 产物校验通过：10 个 jar"
  ls -lh artifacts/jars/
}

case "${1:-}" in
  plan) shift; cmd_plan "$@" ;;
  copy) shift; cmd_copy "$@" ;;
  *) echo "用法: $0 plan <tier> <services> <cached_count> | $0 copy <mode> <services>" >&2; exit 2 ;;
esac
