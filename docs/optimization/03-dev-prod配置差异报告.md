# 03 — dev/prod 配置差异报告

> 性质：只读分析 + 切换方案（待审批）。敏感值已脱敏。
> 原则：**禁止把 dev 全局替换成 prod**，逐服务分析实际生效配置、Namespace、Group、DataId。

---

## 1. 配置来源结构

每个服务（除 aec-ai）有三层配置：
1. `bootstrap.yml`：含 `spring.profiles.active: dev`（**默认写死 dev**）。
2. `bootstrap-dev.yml`：dev 环境 Nacos 引导配置。
3. `bootstrap-prod.yml`：prod 环境 Nacos 引导配置。
4. Nacos 上的 DataId 配置（`aec-common` + 各服务 dataId），`DEFAULT_GROUP`，无 namespace 隔离。

aec-ai 用 `application.yml`（独立 JDBC 配置，见 systemd ExecStart 的 `--ai.datasource.*` 参数）。

## 2. 生效链路

```
systemd ExecStart: -Dspring.profiles.active=dev
        ↓
bootstrap.yml: active=dev（若未被 -D 覆盖）
        ↓
bootstrap-dev.yml → Nacos server-addr=127.0.0.1:8848, 加载 DEFAULT_GROUP 下 dev dataId
        ↓
Nacos aec-common（公共）+ aec-<服务>（专有）→ 覆盖 jar 内默认配置
```

**关键**：生产实际用 `-Dspring.profiles.active=dev` 强制指定 dev，因此 jar 内 `bootstrap.yml` 的 `active: dev` 与实际一致——生产跑的是 dev 配置集。

## 3. 逐服务配置核查表

| # | 服务 | 启动 profile（systemd） | bootstrap.yml 默认 | Nacos dataId | Group | Namespace | 生效配置来源 | 风险 |
|---|---|---|---|---|---|---|---|---|
| 1 | admin-boot | dev | dev | aec-admin + aec-common | DEFAULT_GROUP | 无（public） | Nacos | 高 |
| 2 | aec-ai | dev | application.yml | aec-common | DEFAULT_GROUP | 无 | 命令行 --ai.datasource.* + Nacos | 高（命令行明文密码） |
| 3 | amazon-boot | dev | dev | aec-amazon + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |
| 4 | amazon-adv-boot | dev | dev | aec-amazon-adv + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |
| 5 | aec-data | dev | dev | aec-data + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |
| 6 | erp-boot | dev | dev | aec-erp + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |
| 7 | aec-finance | dev | dev | aec-finance + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |
| 8 | aec-gateway | dev | dev | aec-gateway + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |
| 9 | aec-gen | dev | dev | aec-gen + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |
| 10 | quote-boot | dev | dev | aec-quote + aec-common | DEFAULT_GROUP | 无 | Nacos | 高 |

> Namespace/Group/DataId 结论来自 Nacos 只读 API 列出的 14 个 DataId（全部 DEFAULT_GROUP，无 tenant）。

## 4. dev/prod 配置差异（需逐服务打开 bootstrap-dev/prod.yml 比对）

采集到的事实：
- 10 服务均有 `bootstrap-dev.yml` 和 `bootstrap-prod.yml`。
- Nacos 中仅存在一套 DataId（无 `-dev`/`-prod` 后缀区分），说明 **dev/prod 差异主要体现在 bootstrap 引导的 Nacos 地址/namespace，而非 DataId 内容**。
- aec-common 配置内容（脱敏）：`redis.host=127.0.0.1, redis.port=16379, mysql.host=127.0.0.1, mysql.port=13306`——均指向本地容器，属于当前这套部署的地址，与 profile 无关。

### 差异结论
当前 dev 与 prod 的实质差别有限（Nacos 地址同为 127.0.0.1，配置内容同一套）。**但不能用"差异小"作为直接切换的理由**——需确认：
1. `bootstrap-prod.yml` 是否指向不同 Nacos/namespace。
2. 切换 profile 后是否能读到对应 DataId（若无 prod dataId 会导致启动失败）。
3. 各服务业务配置（邮件/第三方 API/支付）是否有 dev 专用测试值。

## 5. 风险配置清单

| 配置项 | 位置 | 风险 |
|---|---|---|
| `spring.profiles.active=dev` | 10 服务 systemd | dev 调试日志/测试接口可能暴露 |
| `--ai.datasource.password=***` | aec-ai systemd ExecStart | 明文密码 |
| `mysql.password` / `redis.password` | Nacos aec-common | 明文凭证 |
| `zzz-write-test2` / `post-restart-test` / `probe-N` | Nacos DataId | 测试残留配置，应清理 |
| Actuator location | Nginx | 无访问限制（见 P1-5） |

## 6. 逐服务切换方案（待审批）

1. 备份 Nacos 全量配置 + 10 服务 systemd 文件。
2. 逐个服务：对比 `bootstrap-dev.yml` vs `bootstrap-prod.yml`，确认 prod dataId 存在。
3. 先切**非核心服务**（aec-gen、aec-ai）验证，再切核心（erp/amazon/admin）。
4. 每次切换：`systemctl edit` 改 `-Dspring.profiles.active=prod` → daemon-reload → restart → 验证配置读取与业务。
5. 全程观察日志，异常立即回滚。

## 7. 回滚方案

- 单服务回滚：`-Dspring.profiles.active=dev` 改回 → daemon-reload → restart。
- 全局回滚：恢复 Nacos 全量备份 + 全部 systemd 文件 → 重启全部服务。

## 验收标准
所有服务配置来源与实际生效值均有记录，不存在未经核实的配置切换。**当前状态：核查表已完成，切换未执行（状态 C）。**
