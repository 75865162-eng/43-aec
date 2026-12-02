#!/usr/bin/env bash
# 服务器本地编译部署（方式A）：绕开海外 runner 传 1.5GB bundle 的慢链路。
# 用法: build-on-server.sh [commit]
#   commit 可选：指定则 git checkout 到该提交；缺省用当前 HEAD。
# 流程: git 增量更新 -> 私有jar + mvn 后端编译 -> 解压 CI 推送的前端 dist -> 组装 bundle -> 调 server-deploy.sh 原子切换+验收。
# 分工: 后端 jar 在服务器本地编译（阿里云镜像+缓存，根治 1.5GB 国际链路）；
#       前端 dist 由 CI 在内存充足环境编译后推送（$UI_DIST_TAR，约 9-26M）。
# 红线: 严禁在服务器跑 vite build —— 实测即使限制 2048m heap 仍在 gzip 阶段被 OOM killer 杀死(exit 137)，
#       会拖垮同机 10 个生产 Java 服务（服务器仅 7.5Gi 内存）。
set -uo pipefail

TARGET_COMMIT="${1:-}"
# 目录支持环境变量覆盖（默认沿用已验证路径，向后兼容）；CI 通过 SOURCE_DIR 透传。
SRC="${SOURCE_DIR:-/home/ubuntu/aec-src}"
ROOT="${ROOT_DIR:-/opt/wimoor}"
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
# 服务器到 GitHub 的 HTTPS 链路不稳，git fetch 可能无限期挂起（实测卡死）。
# 加 timeout + 有限重试；全部失败时：若已指定 commit 且本地存在该对象则用本地代码
# （兼容 bundle 注入/离线场景），否则明确失败，绝不带过期代码进入编译部署。
FETCH_TIMEOUT="${FETCH_TIMEOUT:-45}"
FETCH_RETRY="${FETCH_RETRY:-3}"
fetch_ok=0
for attempt in $(seq 1 "$FETCH_RETRY"); do
  log "[git] 拉取最新源码（第 $attempt/$FETCH_RETRY 次，超时 ${FETCH_TIMEOUT}s）"
  # 日志写文件，直接判断 timeout+git 的退出码（避免管道 tail 吞掉退出码）
  if timeout "$FETCH_TIMEOUT" git fetch origin main --depth 1 > /tmp/build-on-server-fetch.log 2>&1; then
    tail -3 /tmp/build-on-server-fetch.log
    fetch_ok=1; break
  else
    tail -3 /tmp/build-on-server-fetch.log
  fi
done
if [ "$fetch_ok" -ne 1 ]; then
  if [ -n "$TARGET_COMMIT" ] && git cat-file -e "${TARGET_COMMIT}^{commit}" 2>/dev/null; then
    log "[git][warn] fetch 全部失败，但本地已有目标 commit $TARGET_COMMIT，沿用本地代码继续"
  else
    fail "git fetch 失败 $FETCH_RETRY 次且本地无可用目标 commit；拒绝用过期代码部署（可检查网络或传 TARGET_COMMIT）"
  fi
fi
if [ -n "$TARGET_COMMIT" ]; then
  # 直接判断 git checkout 退出码（管道 tail 会吞掉退出码）
  if git checkout -f "$TARGET_COMMIT" > /tmp/build-on-server-co.log 2>&1; then
    tail -2 /tmp/build-on-server-co.log
  else
    tail -5 /tmp/build-on-server-co.log
    fail "checkout $TARGET_COMMIT 失败（本地无此 commit 对象？）"
  fi
  # 校验 HEAD 确实落到目标 commit，防止静默失败导致用旧代码部署
  [ "$(git rev-parse HEAD)" = "$(git rev-parse "$TARGET_COMMIT^{commit}")" ] \
    || fail "checkout 后 HEAD 与目标 commit $TARGET_COMMIT 不一致"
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

# ---- 4) 前端 dist（严禁在服务器编译：vite build 会 OOM 拖垮生产 JVM） ----
# 服务器仅 7.5Gi 内存且跑 10 个 Java 服务（约 4.8GB），实测 vite build 即使限制
# --max-old-space-size=2048 仍在 computing gzip size 阶段被 OOM killer 杀死（exit 137）。
# 前端 dist 必须由 CI/外部在内存充足的环境编译后，scp 到 $UI_DIST_TAR（约 9-26M，传输不卡）。
UI_DIST_TAR="${UI_DIST_TAR:-/opt/wimoor/.ui-dist.tar.gz}"
[ -f "$UI_DIST_TAR" ] || fail "缺少前端 dist 包: $UI_DIST_TAR（需由 CI 编译后推送；禁止在服务器本地 vite build）"
log "[ui] 使用外部编译的前端 dist: $UI_DIST_TAR ($(du -sh "$UI_DIST_TAR" | cut -f1))"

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
# 品牌改造后 systemd(aec-*.service) 的 ExecStart 指向 aec-*.jar，而构建产出的是
# wimoor-gateway/finance/data/gen/ai.jar（其余服务 jar 名本就与 systemd 一致）。
# 命名不一致会导致 systemd 重启时 "Unable to access jarfile aec-*.jar" 反复失败
# （旧版本目录恰好残留别名才能侥幸启动，一旦换目录即暴露）。此处为全部别名服务
# 同时产出 aec-*.jar，保证 systemd 与 start-all.sh 两条启动路径都命中新版本。
while IFS='|' read -r real alias; do
  cp "$BUNDLE/jars/$real" "$BUNDLE/jars/$alias"
done <<'EOF'
wimoor-ai.jar|aec-ai.jar
wimoor-gateway.jar|aec-gateway.jar
wimoor-finance.jar|aec-finance.jar
wimoor-data.jar|aec-data.jar
wimoor-gen.jar|aec-gen.jar
EOF
# 前端 html（从 CI 推送的 dist tar 解压）
# CI 打包命令为 tar -czf wimoor-ui-dist.tar.gz dist，包内顶层是 dist/ 目录；
# 历史手动包则不带顶层目录。两种格式都兼容：若解压出 html/dist/ 则上移一层，
# 保证 index.html 直接位于 html/ 根，避免前端因多套一层 dist/ 而 404。
mkdir -p "$BUNDLE/html"
tar -xzf "$UI_DIST_TAR" -C "$BUNDLE/html"
if [ -d "$BUNDLE/html/dist" ]; then
  cp -a "$BUNDLE/html/dist/." "$BUNDLE/html/"
  rm -rf "$BUNDLE/html/dist"
  log "[ui] 已剥离 dist/ 顶层目录（兼容 CI artifact 打包格式）"
fi
[ -f "$BUNDLE/html/index.html" ] || fail "前端 dist 解压异常：html/ 下无 index.html"
[ "$(find "$BUNDLE/html" -type f | wc -l)" -gt 100 ] || fail "前端 dist 解压异常（文件数不足）"
# 品牌净化：源码若仍含 wimoor 品牌域名/标识，构建产物在此统一替换为 aec/aecob（落位：服务器端兜底，防止源码回退）
BRAND_FIXED=0
while IFS= read -r -d '' uif; do
  if grep -qi 'wimoor' "$uif" 2>/dev/null; then
    sed -i \
      -e 's#photo\.wimoor\.com#photo.aecob.com#g' \
      -e 's#app\.wimoor\.com#app.aecob.com#g' \
      -e 's#h5\.wimoor\.com#h5.aecob.com#g' \
      -e 's#wimoor-file\.oss-cn-shenzhen\.aliyuncs\.com#aecob-file.oss-cn-shenzhen.aliyuncs.com#g' \
      -e 's#wimoor_supplier_login_#aec_supplier_login_#g' \
      -e 's#wimoor-ui#aec-ui#g' \
      "$uif" && BRAND_FIXED=$((BRAND_FIXED+1))
  fi
done < <(find "$BUNDLE/html" -type f \( -name '*.js' -o -name '*.css' -o -name '*.html' \) -print0)
log "[brand] 前端品牌净化完成：修正 $BRAND_FIXED 个文件（wimoor -> aec/aecob）"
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
