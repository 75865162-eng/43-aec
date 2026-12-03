# 06 — systemd 启动链路分析

> 性质：只读分析 + 配置模板（**未修改生产 systemd**）。事实来源：2026-12-03 生产采集。

---

## 1. 全部服务启动链路图

```
服务器开机
   ↓
systemd 加载 /etc/systemd/system/aec-*.service（11 个单元，全部 disabled！）
   ↓
After=network-online.target docker.service
   ↓
docker.service → 启动 4 个容器（wm-p0-mysql / wm-p0-redis / wm-p0-nacos / wm-p0-nginx）
   ↓
aec-*.service ExecStart: java -jar /opt/aec/current/jars/*.jar
   ↓
current → /opt/aec/releases/4744c5360f28（软链）
   ↓
服务读 Nacos（127.0.0.1:8848）配置 + 连 MySQL(13306)/Redis(16379)
```

## 2. systemd 配置问题清单

| 问题 | 事实 | 影响 |
|---|---|---|
| **全部 disabled** | 11 单元 `disabled` 但 `active`（preset=enabled） | 服务器重启后服务**不会自动拉起**，current 现状靠人工/脚本启动 |
| User=root | 10 个 Java 服务 + port80 | 安全风险（见 09） |
| 无显式服务依赖 | 无 `Requires=`/`Wants=` 指向 Nacos/MySQL/Redis | 仅靠 After=docker.service 保证容器先起，但不保证容器就绪 |
| Restart=on-failure | 有 | 进程崩溃可自恢复，但开机不自启 |
| 无 PrivateTmp/ProtectSystem/NoNewPrivileges | 全部缺失 | 加固不足 |
| 半成品 release | `7df116c902b9` 仅空目录 | 可能是中断部署残留 |

## 3. 关键判断：active 但 disabled 的真相

- 服务当前 active（运行中）但 unit 未 enable → 说明它们是**通过部署脚本或手动 `systemctl start` 启动的**，而非开机自启。
- 需查部署脚本（`scripts/build-on-server.sh`、`deploy/aec-p0/`）确认启动方式，以及是否有 cron/rc.local 兜底。
- 这是高危：**一旦服务器重启（宕机/维护），11 个服务全部不会自动恢复**。

## 4. 建议配置模板（待审批）

```ini
[Unit]
Description=AEC <service>
After=network-online.target docker.service
Wants=network-online.target
# 显式依赖基础设施（建议）
Requires=docker.service

[Service]
Type=simple
User=aec
Group=aec
WorkingDirectory=/opt/aec/current/jars
Environment=JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
EnvironmentFile=/opt/aec/.env  # 敏感凭证外置
ExecStart=/usr/lib/jvm/java-17-openjdk-amd64/bin/java $JAVA_OPTS -jar /opt/aec/current/jars/<service>.jar
Restart=on-failure
RestartSec=10
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ReadWritePaths=/opt/aec/current/jars/logs /data/aec-files

[Install]
WantedBy=multi-user.target
```

## 5. 开机启动顺序（建议）

1. docker.service（容器：mysql → redis → nacos → nginx）
2. 等待 Nacos 健康检查通过（healthcheck + `ExecStartPre` 探测）
3. aec-gateway（网关最后或最先均可，建议业务服务先于网关）
4. 各业务服务（admin/erp/amazon/...）
5. aec-port80（iptables 重定向）

## 6. 故障恢复方案
- 进程崩溃：Restart=on-failure + RestartSec=10 自动拉起。
- 开机自启：`systemctl enable` 全部单元。
- 基础设施未就绪：加 `ExecStartPre` 探测 Nacos/MySQL 端口。

## 7. 回滚方案
- 修改前备份全部 unit 文件（已有 `/opt/aec/systemd-backup-20261202-194206`）。
- 回滚：恢复 unit 文件 → daemon-reload → 恢复 enable/disable 状态。

## 8. 半成品 release 处理
- `7df116c902b9`（14:14，仅空 jars/logs）需确认非进行中部署后归档/删除。
- 保留：`current` 指向的 `4744c5360f28` + 上一完整版本 `ab7eb9aa8d6c`/`d581d89eea5a`。

**当前状态：分析完成（C），生产 systemd 未改。**
