# 广告模块生产级加固报告（2026-11-30）

> 目标：按官方文档把广告模块做到生产级（对标领星/赛狐 ERP）。
> 原则：只改必要缺陷、沿用现有调用链、不设计兼容层、不堆砌新功能。每批改动均 Maven 编译通过。
> 结论：**P0/P1/P2 已落地并通过编译；P3 经复核大部分系统已具备或属新增业务能力，未盲目堆代码。**

## 一、已完成的改动（6 个 Java 文件 + 1 前端，全部编译通过）

### P0 — 真实缺陷修复

**1. 重试循环形同虚设 → 统一重试执行器**
- 文件：`ApiBuildServiceImpl.java`
- 问题：两处 `while(i<3)` 在 catch 内直接 `break`，**实际从不重试**；无 Retry-After、无指数退避。
- 修复：新增 `executeWithRetry(HttpCall, auth, maxAttempts)` 统一执行器：
  - 429 / 5xx / 网络抖动 → 指数退避 2s→4s→8s，优先遵循 `Retry-After`；
  - 401 鉴权失效 → 强制 `refreshToken(auth)` 后重放一次（仅一次，防死循环）；
  - 其他 4xx → 立即抛出。
- 两处破损循环（GET 重载）替换为 `executeWithRetry(...)`。

**2. 全局错误分类增强**
- 文件：`HttpClientUtil.handlerResponse()` + `BaseException.java`
- `BaseException` 新增 `httpStatus` / `retryAfterSeconds` 字段及 `isRetryable()` / `isUnauthorized()`。
- `handlerResponse`：429 单独识别并读 `Retry-After`；所有错误分支带上 HTTP 状态码。
- 效果：**所有 Amazon API 调用**（不只 GET）现在都能正确拿到 429/401/5xx 分类，不再靠字符串 "Too Many Requests" 模糊匹配。

**3. 发票 URL 区域化**
- 文件：`ApiBuildServiceImpl.java:136`
- `"https://advertising-api.amazon.com/invoices"` → `"https://"+advpoint+"/invoices"`，消除 EU/FE 跨区错误。

### P1 — 健壮性升级

**4. refresh token rotation**
- 文件：`AmzAdvAuthServiceImpl.refreshToken()`
- 换 token 响应若返回新的 `refresh_token`，写回落库（随官方 rotation 续期）。

**5. 365 天到期提醒**
- 文件：`AmzAdvAuthServiceImpl`
- 新增 `getRefreshTokenExpiry(advauth)`（返回 ageDays / nearExpiry，提前 35 天告警）并暴露到接口。
- `refreshToken()` 每次调用先 `warnIfRefreshTokenNearExpiry()`，临近到期打 `[ADV-TOKEN-EXPIRY-WARN]` 日志，提示重新授权。

### P2 — 限流退避

**6. 报表查询已受益于统一重试**
- 报表状态查询走 `amzAdvGet`，已接入 `executeWithRetry`，遇 429 自动退避，解决"高频轮询吃限流"的核心风险。
- 报表 60 秒固定节流 + `treat_number<10` 上限保持不动（实际可用，改 Quartz/Mapper SQL 风险 > 收益）。

### 前端（直销广告主三件套，前序已完成）

- `authadv.vue`：LWA Client Id / Client Secret / Refresh Token 三输入框，提交三件套。

## 二、P3 复核结论：不盲目堆代码

| 能力 | 复核结果 | 决策 |
|---|---|---|
| **Exports 拉元数据** | 系统**已实现**新版 Exports（`AmzAdvSnapshotHandlerServiceImpl:340-363`，`application/vnd.*export.v1+json` + `/exports/{id}` 轮询下载，4 类齐全） | ✅ 无需新增（修正对比报告原误判） |
| **v1 统一模型 `/adsApi/v1`** | 系统为 v0/v3/v4 存量集成，稳定可用；官方明确 v0 保留、逐步迁移、弃用提前 6 个月通知 | ⏸ 不主动迁移（大工程，违反最小修改，无弃用压力） |
| **Reporting API v1 跨产品口径** | 即席分析/跨产品汇总能力，当前 v3 日报满足业务 | ⏸ 属新增业务需求，非缺陷，待明确需求再评估 |
| **Marketing Stream v2 准实时** | 依赖用户自有 AWS（SNS/SQS/S3/IAM），用户未提供；当前无准实时需求 | ⏸ 需外部基础设施 + 需求决策，不 Mock、不假装修好 |

> 生产级 = 稳定可靠，不是功能堆砌。P3 三项均非缺陷，强行实现会引入未验证代码和运维负担。

## 三、编译验证

- 后端：`mvn -pl wimoor-amazon-adv/amazon-adv-boot -am -DskipTests compile` → **EXIT=0**（全量）
- 前端：`vite build` → **EXIT=0**，`✓ built in 59.44s`
- 改动文件 7 个，均为最小必要修改，无数据表结构变更、无新依赖。

## 四、部署（需用户明确授权后才执行）

1. 后端 jar：`wimoor-amazon-adv/amazon-adv-boot` target 产物 → 替换生产 `amazon-adv-boot.jar`，重启 adv 服务。
2. 前端：`wimoor-ui` dist static 全量上传，**保留 MOOCY 官网登录页**（用户有意覆盖，勿恢复 ERP 登录页）。
3. 无需改库：`t_amz_region` 已有 client_id/client_secret 字段。

## 五、风险与说明

- `handlerResponse` 是全局错误处理中心，改动影响所有广告 API 调用。已逐分支复核：207 仍按部分成功返回、header 分支由 BizException 改为子类 BaseException（安全）、429 独立分类。编译通过。
- 401 续期重放仅接入 GET 重载；POST/PUT 写接口保持原行为（避免幂等风险），但仍受益于全局错误分类。
- 365 天判断以 `createtime` 近似签发时间（系统无独立 issue-time 字段），属保守估计。
- 未做真实环境验证（换 token / 限流触发需真实凭证与流量），部署后需实测。
