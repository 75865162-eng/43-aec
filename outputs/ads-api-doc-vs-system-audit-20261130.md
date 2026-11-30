# 亚马逊官方 Ads API 配置文档 vs 现有系统 全面对比（2026-11-30）

> 依据：用户提供的《亚马逊官方文档 Ads-API 官方文档配置手册》（采集 2026-11-05，含 11 章导读 + 逐 operation 定义）。
> 对象：`/workspace/tt/wimoor/wimoor-amazon-adv`（amazon-adv-boot）。
> 方法：文档 11 章逐条 × 代码实证（文件:行号）。结论分四档：**已符合 / 需升级 / 需修改 / 可优化**。

## 一、总览结论

系统是一套**成熟但偏旧**的实现：核心链路（授权→三件套→换 token→抓 profile→报表→下载）齐全，SP/SB/SD 活动管理 CRUD 完备，Header 四件套、vendor 媒体类型、nextToken 分页、307 下载、gzip 解压都已落地。

主要差距集中在 **4 处工程健壮性**（限流退避、401 续期、token 365 天、区域硬编码）和 **1 处代际升级**（v0/v2/v3 → v1 统一模型）。另有 Marketing Stream / Exports / Reporting v1 三项**新取数能力**文档推荐、系统未用。

一个好消息：本轮刚做的"三件套 + 区域化 token 端点"改造，正好命中文档上线检查清单第 2/3 项。

## 二、逐项对比表

| # | 文档要求（依据） | 系统现状（证据） | 判定 |
|---|---|---|---|
| 1 | API host 按 NA/EU/FE 切换（1.2、检查项1） | `ApiBuildServiceImpl:73` `"https://"+advpoint+"/v2"+url`，advpoint 取 t_amz_region（NA/EU/FE 已分） | ✅ 已符合 |
| 2 | 换 token 走各区域端点（1.3、检查项2） | 本轮改 `AmzAdvAuthServiceImpl.getTokenUrl()` → api.amazon.com / .co.uk / .co.jp | ✅ 已符合（本轮修复） |
| 3 | 授权页前缀按区域（1.3、检查项3） | `AdvertController.bindUrlAction:409+` NA=www.amazon.com、EU=eu.account.amazon.com、FE=apac.account.amazon.com | ✅ 已符合 |
| 4 | 四必需 Header（5.1、7.3） | ClientId/Scope/Authorization/Content-Type 齐全（`ApiBuildServiceImpl:76-79` 等）；Bearer 由 `AmzAdvAuth.getAccessToken():106` 自动补 | ✅ 已符合 |
| 5 | vendor 媒体类型防 415（5.2、检查项7） | v3 写接口用 `application/vnd.spCampaign.v3+json`（`AmzAdvCampaignServiceImpl:118-122`）、keyword v3、report v3（`:393`） | ✅ 已符合（部分接口仍 application/json，见 #16） |
| 6 | 报表创建/轮询/307下载/gzip（7.2、7.3） | `AmzAdvReportTreatServiceImpl:350` POST /reporting/reports；`AmzAdvReportHandlerServiceImpl:241` 轮询；`HttpClientUtil:517-537` 307 手动取 Location、`:661-762` gzip | ✅ 已符合 |
| 7 | 分页 nextToken（检查项11） | `AmzAdvSnapshotHandlerApiServiceImpl:145-149` 等多处翻 nextToken | ✅ 已符合 |
| 8 | 批量 success/error 数组（5.3、检查项10） | `AmzAdvCampaignServiceImpl:161-162` 解析 success/error；但 `HttpClientUtil:89` 把 207 整体当成功 | ⚠️ 部分符合（见 #14） |
| 9 | 429 按 Retry-After + 指数退避（5.5、检查项17） | `ApiBuildServiceImpl:48-64` 只匹配字符串 "Too Many Requests"；`:224-236` 重试循环 catch 内直接 `break`（**实际从不重试**），无 Retry-After、无指数退避 | 🔴 需修改 |
| 10 | 401 先续期再重试（7.1 检查项5、3.4） | `ApiBuildServiceImpl:176-178` 401 原样抛出；`AmzAdvAuthServiceImpl:500-507` 只 evict 缓存，**不触发续期重试**；靠 55 分钟定时刷新兜底 | 🟠 需升级 |
| 11 | refresh token 365 天到期提醒 + rotation（3.5、检查项6） | `refreshToken():192-229` 只更新 access_token，**不写回 refresh_token、无 rotation、无 365 天提醒** | 🟠 需升级 |
| 12 | 发票等 URL 区域化（检查项1） | `ApiBuildServiceImpl:136` 发票 URL 硬编码 `advertising-api.amazon.com/invoices`，EU/FE 调用跨区 | 🟠 需升级 |
| 13 | 新项目优先 v1 统一模型（1.4、检查项18） | 全仓无 `/adsApi/v1`；SP 用 v3 按产品路径、SB 用 `/sb/v4/`、SD `/sd/`、报表 `/v2/`（存量集成） | 🟡 可优化（非必须） |
| 14 | 207 遍历 error[] 按 index 定位（5.3、检查项10） | `HttpClientUtil:89` 将 207 直接视为成功，无统一 error[] 中间件 | 🟡 可优化 |
| 15 | 报表按 15 分钟 P99 指数退避轮询（检查项15） | `AmzAdvReportHandlerServiceImpl:183-190` 固定 `Thread.sleep(60000)`，非指数退避；有 `treat_number<10` 上限 | 🟡 可优化（当前可用） |
| 16 | SB 活动用 v4、Content-Type 按资源（检查项19、5.2） | SB 已用 `/sb/v4/` ✓；但通用接口仍 `application/json`，个别资源可能 415 | 🟡 可优化 |
| 17 | Marketing Stream v2 准实时取数（7.1、8.2） | 未使用，系统仅日报级报表 | 🔵 可选增强 |
| 18 | Exports 拉元数据 + 报表拉绩效 join（8.1、检查项16） | **已实现**：`AmzAdvSnapshotHandlerServiceImpl:340-363` 用新版 Exports（`application/vnd.*export.v1+json` + `/exports/{id}` 轮询下载），4 类齐全；部分实体仍用 list+nextToken 拉取 | ✅ 已符合（复核修正） |
| 19 | Reporting API v1 跨产品统一口径（7.4、7.5） | 未使用，沿用 v3/v2 | 🔵 可选增强 |
| 20 | 请求成功后写接口返回对象加 Prefer（检查项12） | 未见 `Prefer: return=representation` | 🔵 可选增强（低优先） |

图例：✅ 已符合 · 🔴 需修改（缺陷/高风险）· 🟠 需升级（健壮性）· 🟡 可优化（非必须）· 🔵 可选增强（新能力）

## 三、升级建议（按优先级，供拍板）

### P0 — 建议修（真实缺陷）
1. **重试循环失效**（#9）：`ApiBuildServiceImpl:224-236` 的 `while(i<3)` 在 catch 里无条件 `break`，从不重试。改为：429/5xx 读 `Retry-After` + 指数退避（2/4/8s），其他 4xx 直接失败。这是最明确的 bug。
2. **发票 URL 区域化**（#12）：`ApiBuildServiceImpl:136` 改为 `"https://"+regionObject.getAdvpoint()+"/invoices"`，与其余接口一致，消除 EU/FE 跨区。

### P1 — 建议升级（健壮性）
3. **401 被动续期重试**（#10）：捕获 401 → 强制 refreshToken → 重放请求一次。
4. **token 到期管理**（#11）：refresh token 成功时写回（若返回新值），记录签发时间；365 天到期前提示重新授权（可用 Quartz 扫描 + 站内信/日志告警）。
5. **207 error[] 处理**（#14）：批量接口统一遍历 error[] 按 index 定位逐条对账，不再把 207 整体当成功。

### P2 — 可优化（非必须，看资源）
6. 报表轮询改指数退避（#15）。
7. 评估 v1 统一模型迁移（#13）——**大工程**，官方说"最终替代 v0"，但当前 v0/v2/v3 稳定，**不建议主动迁移**，除非某资源被弃用（官方弃用提前 6 个月通知）。

### P3 — 新能力（另立需求）
8. Marketing Stream v2（准实时）、Exports（元数据）、Reporting v1（跨产品口径）——三项属于"扩能力"而非"修问题"，需单独评估业务是否要。

## 四、本轮已命中的文档检查项

- 检查项 2（换 token 各区域端点）✅ 本轮 `getTokenUrl()` 改造
- 直销广告主三件套同源（3.1/3.2）✅ 本轮 `saveByRefreshToken` 改造

## 五、说明

- 文档为 2026-11-05 抓取快照，关键数值（限额、枚举、接口数）落地前应再对照官方定义页复核（文档 1533 行自述）。
- 本次为**只读对比审查，未改动任何代码**。P0/P1 是否执行、执行到哪一档，请你拍板后再动手。
