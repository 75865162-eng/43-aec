#!/usr/bin/env bash
# 新同事/新机器一次性初始化：安装 2 个私有 jar 到本地 Maven 仓库。
#
# 背景：ocean.client.java.biz.jar 与 aop-sdk-message-0.9.0.jar 不在 Maven 中央仓库，
# 随源码放在 aec/aec-erp/erp-boot/src/main/resources/lib/（已纳入 git）。
# 直接于仓库根执行 `mvn -am package` 时，依赖解析早于 erp-boot 的 clean 阶段，
# install-file 来不及执行，导致报 "Could not resolve com.biz:biz / alibaba.message"。
# 本脚本先把 jar 显式 install 到本地仓库，再编译即可通过；幂等，可重复执行。
#
# 用法：bash scripts/init-private-jars.sh [JAVA_HOME 路径]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LIB="$ROOT/aec/aec-erp/erp-boot/src/main/resources/lib"

if [ $# -ge 1 ] && [ -d "$1" ]; then
  export JAVA_HOME="$1"
fi

echo "[init-private-jars] 仓库根: $ROOT"

missing=0
for j in ocean.client.java.biz.jar aop-sdk-message-0.9.0.jar; do
  if [ ! -f "$LIB/$j" ]; then
    echo "[init-private-jars] 缺失源码 jar: $LIB/$j" >&2
    missing=1
  fi
done
if [ "$missing" -ne 0 ]; then
  echo "[init-private-jars] 私有 jar 未随代码拉取，请确认 git 已包含 resources/lib 目录。" >&2
  exit 1
fi

echo "[init-private-jars] 安装 ocean.client.java.biz.jar -> com.biz:biz:1.0"
mvn -B -q install:install-file \
  -Dfile="$LIB/ocean.client.java.biz.jar" \
  -DgroupId=com.biz -DartifactId=biz -Dversion=1.0 -Dpackaging=jar

echo "[init-private-jars] 安装 aop-sdk-message-0.9.0.jar -> alibaba.message:alibaba.message:0.9.0"
mvn -B -q install:install-file \
  -Dfile="$LIB/aop-sdk-message-0.9.0.jar" \
  -DgroupId=alibaba.message -DartifactId=alibaba.message -Dversion=0.9.0 -Dpackaging=jar

echo "[init-private-jars] 完成。本地仓库已就绪，可执行后端编译。"
