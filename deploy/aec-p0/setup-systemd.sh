#!/usr/bin/env bash
# 生成并安装 10 个 AEC Java 服务的 systemd unit（优雅停止 + 失败自重启）。
# 用法: setup-systemd.sh <发布根目录，默认 /opt/aec>
#   setup-systemd.sh /opt/aec
# 说明:
#   - ExecStart 指向 current 软链下的 jar，配合 server-deploy.sh 原子切换实现版本升级。
#   - ExecStop 用 SIGTERM，给服务 30 秒优雅退出（处理完在途请求/任务），超时 systemd 自动 KILL。
#   - Restart=on-failure 失败自启；RestartSec=5 避免频繁重启风暴。
#   - 不再使用 nohup + pgrep，进程由 systemd 统一管理。
set -euo pipefail

ROOT="${1:-/opt/aec}"
CURRENT="$ROOT/current"
UNIT_DIR="/etc/systemd/system"
LOGS="$ROOT/logs"
mkdir -p "$LOGS"

# 服务清单：名称 | jar 相对路径 | 额外 JVM/应用参数
# 端口由各服务自身配置决定；actuator 非全量可用，健康检查用网关 8080 入口。
# 注意：必须用数组逐行声明；`read -r -a SERVICES <<EOF` 只读第一行，曾导致只生成 gateway 一个 unit。
# jar 路径统一指向 CI 产物稳定目录 $CURRENT/jars/（产物名与 jar-scope.sh 第三列、
# server-deploy.sh 的版本目录布局一致）。旧的 aec/.../target/xxx.jar 在部署包里
# 根本不存在，是历史上必须手工添加 override.conf 硬编码 release hash 的根因，已废弃。
SERVICES=(
"gateway|jars/aec-gateway.jar||"
"admin|jars/admin-boot.jar||"
"erp|jars/erp-boot.jar||"
"amazon|jars/amazon-boot.jar||"
"amazon-adv|jars/amazon-adv-boot.jar|-Xms256m -Xmx1024m -XX:+UseG1GC -XX:MaxMetaspaceSize=256m|"
"finance|jars/aec-finance.jar||"
"data|jars/aec-data.jar||"
"gen|jars/aec-gen.jar||"
"quote|jars/quote-boot.jar||"
"ai|jars/aec-ai.jar||--server.port=8110 --ai.persistence=jdbc '--ai.datasource.url=jdbc:mysql://127.0.0.1:13306/db_ai?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai' --ai.datasource.username=root --ai.datasource.password=123456"
)

# 架构升级(494bb53d)后 jar 为 JDK17 字节码，运行时须用 JDK17，否则 UnsupportedClassVersionError。
JAVA_HOME_BIN=/usr/lib/jvm/java-17-openjdk-amd64/bin/java
[ -x "$JAVA_HOME_BIN" ] || JAVA_HOME_BIN=/usr/lib/jvm/java-11-openjdk-amd64/bin/java
[ -x "$JAVA_HOME_BIN" ] || JAVA_HOME_BIN="$(command -v java)"

echo "[systemd] 生成 unit，jar 根目录: $CURRENT/jars"

for entry in "${SERVICES[@]}"; do
  IFS='|' read -r name jar jvm app <<< "$entry"
  JVM_OPTS="${jvm:-}"
  [ -z "$JVM_OPTS" ] && JVM_OPTS="-Xmx480m -XX:+UseSerialGC -XX:MaxMetaspaceSize=180m"
  unit="$UNIT_DIR/aec-$name.service"
  cat > "$unit" <<EOF
[Unit]
Description=AEC $name service
After=network-online.target docker.service
Wants=network-online.target

[Service]
Type=simple
User=root
WorkingDirectory=$CURRENT/jars
Environment=JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
ExecStart=$JAVA_HOME_BIN $JVM_OPTS -Dspring.profiles.active=dev -DNACOS_SERVER_ADDR=127.0.0.1:8848 -jar $CURRENT/$jar $app
ExecStop=/bin/kill -TERM \$MAINPID
KillMode=mixed
TimeoutStopSec=30
Restart=on-failure
RestartSec=5
StandardOutput=append:$LOGS/$name.log
StandardError=append:$LOGS/$name.err.log

[Install]
WantedBy=multi-user.target
EOF
  echo "  生成 $unit"
done

# 规范化历史手工 override.conf 里硬编码的 release hash jar 路径。
# 背景：早期 unit 的 jar 路径错误，运维把 jar 放进 releases/<hash>/jars/ 并加
# override.conf 覆盖 ExecStart；这会让每次新版本部署后服务仍加载旧 hash 的 jar，
# 造成"升级不生效/图片修复回退"。统一替换为 current 稳定路径，保留文件里原有
# JVM 参数（如 amazon-adv 的 G1GC 调优）不变，幂等。
for odir in /etc/systemd/system/aec-*.service.d; do
  [ -d "$odir" ] || continue
  ov="$odir/override.conf"
  [ -f "$ov" ] || continue
  if grep -qE "$ROOT/releases/[0-9a-f]+/jars" "$ov"; then
    sed -i -E "s#$ROOT/releases/[0-9a-f]+/jars#$CURRENT/jars#g" "$ov"
    echo "[systemd] 已规范化 override: $ov"
  fi
done

systemctl daemon-reload
echo "[systemd] daemon-reload 完成"
echo "[systemd] 启用开机自启（按需）:"
echo "  systemctl enable aec-gateway aec-admin aec-erp aec-amazon aec-amazon-adv aec-finance aec-data aec-gen aec-quote aec-ai"
