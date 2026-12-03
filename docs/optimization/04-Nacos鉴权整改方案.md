# 04 — Nacos 鉴权整改方案

> 性质：完整整改方案（**待人工审批，未执行**）。
> 事实来源：2026-12-03 生产只读采集。敏感值已脱敏。

---

## 1. 现状与风险

### 实测事实
| 检测项 | 结果 | 含义 |
|---|---|---|
| Nacos 版本 | 2.3.0（standalone） | 支持鉴权，但需显式开启 |
| `auth_system_type` | nacos | 使用内置鉴权体系 |
| `auth_enabled` | **false** | 鉴权关闭 |
| 未鉴权读 `aec-common` | **HTTP 200** | 任何人可读取全部配置（含数据库/Redis/邮件/阿里云/Amazon/微信/飞书/AI 凭证） |
| 默认凭证 `nacos/nacos` 登录 | **HTTP 200** | 若确认可用，可直接篡改配置和服务注册 |
| DataId 数量 | 14 个，全 `DEFAULT_GROUP` | 无 namespace 隔离，无权限分层 |
| 客户端登录凭证配置 | systemd 中未见 | 客户端当前无认证能力配置 |

### 风险评级：**高危（可直接导致配置泄露 + 服务劫持）**

---

## 2. 兼容性检查（任务书要求：不能只服务端开鉴权）

| 检查项 | 结论 |
|---|---|
| Nacos 服务端版本 | 2.3.0，支持 `nacos.core.auth.enabled` + token.secret.key |
| 客户端（Spring Cloud Alibaba 2021.0.6.2 / Boot 2.7.18） | bootstrap.yml 支持 `spring.cloud.nacos.username/password` |
| 客户端（当前 WIP：Alibaba 2023.0.3.3 / Boot 3.3.9） | 同样支持，配置键一致 |
| 版本兼容 | 2.3.0 服务端 + 2021/2023 客户端均兼容鉴权，无版本障碍 |

**关键**：必须服务端 + 全部客户端协同切换，否则所有服务无法读取配置/注册。

---

## 3. 完整实施方案

### 阶段 0：备份（必做）
- 现有 Nacos 全量备份：`/opt/aec/nacos-full-backup-20261203-014718`（只读确认存在）。
- 切换前再导出一次：`curl 'http://127.0.0.1:8848/nacos/v1/cs/configs/export?dataId=...'` 或用控制台导出。
- 备份 `conf/application.properties`（含当前鉴权配置）。

### 阶段 1：客户端预置认证参数（服务端未开鉴权时兼容）
在 10 服务 `bootstrap-dev.yml`/`bootstrap-prod.yml` 增加：
```yaml
spring:
  cloud:
    nacos:
      username: ${NACOS_USER:nacos}
      password: ${NACOS_PWD:***}
```
> 密码通过环境变量注入（systemd EnvironmentFile 或安全配置管理），不写死在仓库。

逐个重启服务，确认在无鉴权服务端下仍能正常读取配置（Nacos 对带认证的请求在未开鉴权时忽略凭证，向后兼容）。

### 阶段 2：服务端开启鉴权
修改 `conf/application.properties`：
```properties
nacos.core.auth.enabled=true
nacos.core.auth.system.type=nacos
nacos.core.auth.plugin.nacos.token.secret.key=<≥32字符随机密钥>
nacos.core.auth.server.identity.key=<自定义>
nacos.core.auth.server.identity.value=<自定义随机值>
```
重启 Nacos 容器（`wm-p0-nacos`）。**此步需人工审批执行。**

### 阶段 3：验证
- 未鉴权读 aec-common 应返回 403。
- 默认 `nacos/nacos` 登录应失败（需先修改默认管理员密码）。
- 10 服务用凭证正常读取配置、注册服务、业务正常。
- 修改默认管理员密码：`PUT /nacos/v1/auth/users`。

### 阶段 4：权限隔离
- 按服务创建 namespace，拆分 DataId。
- 创建只读/读写角色，敏感配置（aec-common）单独授权。
- 清理测试 DataId：`zzz-write-test2`、`post-restart-test`、`probe-N`。

---

## 4. 敏感凭证外置方案

当前明文凭证位置：
- Nacos aec-common：`mysql.password`、`redis.password`、`spring.datasource.password`。
- aec-ai systemd：`--ai.datasource.password=***`。
- 各服务可能还有邮件/阿里云/Amazon/微信/飞书凭证（需逐 DataId 检查）。

外置方案：
1. 引入配置加密（如 Jasypt）或环境变量占位符 `${SECRET_XXX}`。
2. systemd 用 `EnvironmentFile=` 指向 root-only 权限文件（600）。
3. 仓库中只保留占位符，真实值走安全配置管理。

---

## 5. 分批切换顺序与回滚

| 批次 | 服务 | 动作 |
|---|---|---|
| 0 | — | 全量备份 Nacos + systemd |
| 1 | aec-gen, aec-ai | 客户端加凭证 → 验证 |
| 2 | gateway, admin, data, finance | 客户端加凭证 → 验证 |
| 3 | erp, amazon, amazon-adv, quote | 客户端加凭证 → 验证 |
| 4 | Nacos 服务端 | 开鉴权 + 改管理员密码 → 全量验证 |

**回滚**：
- 客户端回滚：移除认证参数（服务端开鉴权后不能移除，需同步）。
- 服务端回滚：`auth.enabled=false` 改回 → 重启 Nacos → 恢复原配置。
- 完整回滚：恢复 Nacos 全量备份 + 全部服务原配置。

---

## 6. 验收标准
- 未鉴权访问全部返回 403。
- 全部服务带凭证正常运行，业务无中断。
- 敏感凭证无明文入库。
- 有完整备份与回滚验证记录。

**当前状态：方案完成（C），生产未改。未经批准不得修改生产 Nacos。**
