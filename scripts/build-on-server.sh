#!/usr/bin/env bash
# 服务器本地编译部署（方式A）：绕开海外 runner 传 1.5GB bundle 的慢链路。
# 用法: build-on-server.sh [commit]
#   commit 可选：指定则 git checkout 到该提交；缺省用当前 HEAD。
# 流程: git 增量更新 -> 私有jar + mvn 编译 -> 前端 pnpm build -> 组装 bundle(对齐 server-deploy.sh 契约) -> 调 server-deploy.sh 原子切换+验收。
# 红线: 生产端编译必须限制内存（10 个 Java 服务共约 4.8GB），前端 vite build 用 2048m heap 防止拖垮生产。
set -uo pipefail

TARGET_COMMIT="${1:-}"
SRC="/home/ubuntu/aec-src"
ROOT="/opt/wimoor"
BUNDLE="$ROOT/.build-bundle"

log() { echo "[$(date '+%H:%M:%S')] $*"; }
fail() { echo "[FATAL] $*" >&2; exit 1; }

# ---- 0) 单实例互斥 ----
LOCK="$ROOT/.build.lock"
if ! mkdir "$LOCK" 2>/dev/null; then
  fail "另一个 build-on-server 正在运行（锁: $LOCK）"
fi
trap 'rmdir "$LOCK" 2>/dev/null || true' EXIT

log "=== 方式A：服务器本地编译部署 ==="

# ---- 1) 源码增量更新 ----
cd "$SRC" || fail "源码目录不存在: $SRC"
log "[git] 拉取最新源码"
git fetch origin main --depth 1 2>&1 | tail -3
if [ -n "$TARGET_COMMIT" ]; then
  git checkout -f "$TARGET_COMMIT" 2>&1 | tail -2
else
  git reset --hard origin/main 2>&1 | tail -2
fi
COMMIT=$(git rev-parse --short HEAD)
log "[git] 当前 HEAD: $COMMIT"

# ---- 2) 私有 jar 安装 ----
cd "$SRC/wimoor/wimoor-erp/erp-boot" || fail "缺失 erp-boot 目录"
log "[jar] 安装私有 jar"
mvn -B -q install:install-file \
  -Dfile=src/main/resources/lib/ocean.client.java.biz.jar \
  -DgroupId=com.biz -DartifactId=biz -Dversion=1.0 -Dpackaging=jar 2>&1 | tail -2
mvn -B -q install:install-file \
  -Dfile=src/main/resources/lib/aop-sdk-message-0.9.0.jar \
  -DgroupId=alibaba.message -DartifactId=alibaba.message -Dversion=0.9.0 -Dpackaging=jar 2>&1 | tail -2

# ---- 3) 后端全量编译（服务器 .m2 缓存复用，阿里云镜像） ----
cd "$SRC/wimoor" || fail "缺失 wimoor 目录"
FULL="wimoor-gateway,wimoor-admin/admin-boot,wimoor-erp/erp-boot,wimoor-amazon/amazon-boot,wimoor-amazon-adv/amazon-adv-boot,wimoor-finance,wimoor-data,wimoor-gen,wimoor-quote/quote-boot,wimoor-ai"
log "[mvn] 全量编译 10 个服务（阿里云镜像 + 本地缓存）"
mvn -B -pl "$FULL" -am -DskipTests -Dmaven.test.skip=true -Djava.version=11 package \
  > /tmp/build-on-server-mvn.log 2>&1 || { tail -30 /tmp/build-on-server-mvn.log; fail "后端编译失败"; }
grep -q "BUILD SUCCESS" /tmp/build-on-server-mvn.log || { tail -30 /tmp/build-on-server-mvn.log; fail "后端编译未成功"; }
log "[mvn] 编译成功"

# ---- 4) 前端编译（限制内存，防止拖垮生产 JVM） ----
cd "$SRC/wimoor/wimoor-ui" || fail "缺失 wimoor-ui 目录"
log "[pnpm] 前端编译（NODE_OPTIONS=2048m 保护生产内存）"
export NODE_OPTIONS=--max-old-space-size=2048
pnpm install --frozen-lockfile > /tmp/build-on-server-pnpm.log 2>&1 || { tail -20 /tmp/build-on-server-pnpm.log; fail "pnpm install 失败"; }
pnpm run build >> /tmp/build-on-server-pnpm.log 2>&1 || { tail -20 /tmp/build-on-server-pnpm.log; fail "前端编译失败"; }
[ -d dist ] || fail "前端 dist 未生成"
log "[pnpm] 前端编译成功: $(du -sh dist | cut -f1)"

# ---- 5) 组装 bundle（对齐 server-deploy.sh 契约） ----
log "[bundle] 组装部署包"
rm -rf "$BUNDLE" && mkdir -p "$BUNDLE"
# jar：复用 jar-scope.sh 的映射，统一命名
while IFS='|' read -r svc path name; do
  mkdir -p "$BUNDLE/jars"
  cp "$SRC/$path" "$BUNDLE/jars/$name" 2>/dev/null || fail "缺失 jar: $path"
done <<'EOF'
gateway|wimoor/wimoor-gateway/target/wimoor-gateway.jar|wimoor-gateway.jar
admin|wimoor/wimoor-admin/admin-boot/target/admin-boot.jar|admin-boot.jar
erp|wimoor/wimoor-erp/erp-boot/target/erp-boot.jar|erp-boot.jar
amazon|wimoor/wimoor-amazon/amazon-boot/target/amazon-boot.jar|amazon-boot.jar
amazon-adv|wimoor/wimoor-amazon-adv/amazon-adv-boot/target/amazon-adv-boot.jar|amazon-adv-boot.jar
finance|wimoor/wimoor-finance/target/wimoor-finance.jar|wimoor-finance.jar
data|wimoor/wimoor-data/target/wimoor-data.jar|wimoor-data.jar
gen|wimoor/wimoor-gen/target/wimoor-gen.jar|wimoor-gen.jar
quote|wimoor/wimoor-quote/quote-boot/target/quote-boot.jar|quote-boot.jar
ai|wimoor/wimoor-ai/target/wimoor-ai-2.0.0.jar|wimoor-ai.jar
EOF
[ "$(find "$BUNDLE/jars" -name '*.jar' | wc -l)" -eq 10 ] || fail "jar 数量不足 10"
# 前端 html
mkdir -p "$BUNDLE/html"
cp -a "$SRC/wimoor/wimoor-ui/dist/." "$BUNDLE/html/"
# 部署脚本 / 文档 / 工具
cp -a "$SRC/deploy" "$BUNDLE/deploy"
cp -a "$SRC/docs" "$BUNDLE/docs"
cp -a "$SRC/scripts" "$BUNDLE/scripts"
# 校验清单（排除隐藏文件，与 CI 一致）
( cd "$BUNDLE" && find . -type f ! -name 'SHA256SUMS' ! -name '.*' -print0 | sort -z | xargs -0 sha256sum > SHA256SUMS )
# 发布元数据
FULL_SHA=$(git rev-parse HEAD)
cat > "$BUNDLE/release.json" <<EOF
{
  "commit": "$FULL_SHA",
  "branch": "main",
  "built_at": "$(date -u +%Y-%m-%dT%H:%M:%SZ)",
  "change_tier": "full",
  "change_types": "local-build",
  "services": [],
  "jar_count": 10,
  "files": $(cd "$BUNDLE" && find . -type f ! -name 'SHA256SUMS' ! -name '.*' | wc -l)
}
EOF
log "[bundle] 组装完成: $(du -sh "$BUNDLE" | cut -f1), jar=10"

# ---- 6) 调用 server-deploy.sh（复用验收/回滚/证书） ----
log "[deploy] 调用 server-deploy.sh"
bash "$BUNDLE/deploy/wimoor-p0/server-deploy.sh" "$BUNDLE" "$ROOT"
log "=== 完成 ==="
