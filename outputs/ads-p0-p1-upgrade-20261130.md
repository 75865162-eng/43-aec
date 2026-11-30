# 广告模块 P0-P1 对标升级改造报告

> 日期：2026-11-30　性质：本地代码改造 + 编译验证；**未部署、未改数据库、未改数据契约**
> 目标：对标领星/赛狐成熟 ERP，按上轮《差距报告》的 P0/P1 分档执行。

---

## 一、总体结论

P0-P1 共 7 项，按"**能安全落地的做实、需业务决策的如实标注**"处理：

| 档 | 项 | 处理结果 |
|---|---|---|
| P0-1 | 分时策略空桩补全 | ⏸️ **判断为废弃死代码，未复活**（见 §3.1） |
| P0-2 | 广告写接口权限校验 | ⏸️ **需业务决策，未改**（见 §3.2） |
| P0-3 | 预警推送接入 | ✅ **已做**：授权到期 + 监控告警主动发邮件 |
| P1-1 | 自动化规则闭环 | ✅ **部分做**：告警主动触达；自动调价需决策（见 §3.3） |
| P1-2 | Excel 批量导入 | ✅ **已做**：SP/SB 关键词 Excel 导入（后端+前端） |
| P1-3 | 广告花费摊 SKU 利润 | ⏸️ **需业务决策，未做**（见 §3.4） |
| P1-4 | 目标 ACOS 出价 | ⏸️ **需业务决策，未做**（见 §3.5） |

**编译验证**：后端 Maven 全量 `compile` EXIT=0；前端 Vite `build` EXIT=0（58.59s），新功能已进入打包产物。

---

## 二、已落地改造详情

### P0-3 预警推送接入（真实发邮件）

复用现成的 `AdminClientOneFeignManager.sendBoss(SysEmailDTO)`（admin 侧查公司 `bossEmail` 发 HTML 邮件）。

1. **授权到期提醒**：`AmzAdvAuthServiceImpl.warnIfRefreshTokenNearExpiry()`
   - 原：只 `System.err.println`
   - 现：临近 365 天到期时，**异步**发邮件给公司管理员，含 authId/站点/已用天数
   - 节流：同一授权 30 天内只发一次（`ConcurrentHashMap` + 时间戳），避免每次刷新轰炸
   - 异常全吞，不影响换 token 主链路

2. **监控告警触达**：`AmzAdvRemindServiceImpl.notifyRemindIfNew()`
   - 原：命中阈值只 `updateRemindIswarn` 打 `iswarn=1` 标记，没人看
   - 现：命中瞬间（iswarn 0→1 翻转）**异步**发邮件，含监控指标/阈值/活动ID
   - 链路：profileid → profile → auth → shopid → sendBoss；两端 `@Lazy` 打断循环依赖
   - 仅在状态翻转时发，未翻转不重复发

### P1-2 Excel 批量导入关键词

后端 `AdvertKeywordManagerController.importKeywordsAction`：
- `POST /amazonadv/api/v1/advKeywordManager/importKeywords/{profileid}/{campaignType}`（multipart）
- 模板列：**关键词 | 匹配类型 | 竞价 | 活动ID | 广告组ID**
  - 匹配类型支持中文（广泛/词组/精准）与英文（broad/phrase/exact）归一
  - 活动ID/广告组ID 可留空，用参数 `campaignId`/`adGroupId` 兜底
  - 兼容 POI 3.x 单元格类型（数字/布尔/公式/字符串）
- 解析后复用现有 `amzCreateKeywords`（SP/SB 分支），**不改数据契约**
- 返回 total/success/skipped 统计

前端：
- `advKeywordsApi.js` 新增 `importKeywords`（FormData 上传）
- `keyword.js` 新增 `importKeywordsExcel`（组装 FormData + 结果提示 + 刷新回调）
- `sp/listKeywords.vue` 工具栏加"导入关键词"按钮 + 隐藏 file input

---

## 三、未做项的原因（需你拍板）

### 3.1 P0-1 分时策略空桩 — 判断为废弃死代码
代码证据：`AdvertScheduleManageController.addplan()` 只拼 Map 直接 `return "SUCESS"`，`AdvSchedulePlanServiceImpl.saveMyTimeTask()` 空实现 `return 0`。
**但前端已无人调用这套端点**——`schedule_plan.vue` 实际用的是亚马逊原生预算规则 API（`/campaign/budgetRules/*`），全前端搜不到 `addplan`/`updateplan`/`saveMyTimeTask` 的调用。
补全它 = 复活一套没人用的功能，需跨模块注册 Quartz job（改 admin-api + admin Quartz），违反"最小修改"。**建议：确认后彻底删除这批死代码，而非补全。**

### 3.2 P0-2 写接口权限校验 — 有锁死风险
这套架构是**网关统一鉴权**：`SecurityGlobalFilter` 读 Redis `system:perm_roles_rule:url:` 按 URL+角色匹配，**没配规则的 URL 默认放行**。广告接口无规则 → 默认放行。
正确改法不是加代码注解（会破坏架构），而是往 `t_sys_permission` 补广告 URL 规则。但：
- 一旦加规则，不在授权角色里的用户会被挡在外面，**有把超管/运营锁死的风险**
- 需要知道线上角色体系与"哪些角色能改广告"

**建议**：你确认广告模块的角色授权范围后，我出一份幂等 SQL 补规则（可先只覆盖写接口，且确保超管角色在列）。

### 3.3 P1-1 自动调价闭环 — 缺配置载体
完整闭环 = 命中阈值后自动调价/调预算/启停/加否词。执行器 `AmzAdvTimeTaskHandlerServiceImpl.timeTask()` **现成可用**，但提醒表 `t_amz_adv_remind` **没有 action 字段**，配不了"命中后做什么动作/调到多少"。
要做需：加 DDL 字段（改数据契约）+ 前端配置界面 + 业务规则定义。**本次先做实"告警主动触达"（§2），自动执行列为需拍板。**

### 3.4 P1-3 广告花费摊 SKU 利润 — 缺 Feign + 口径决策
- 数据字段齐：`t_amz_advert_report` 有 sku/spend/acos，商品侧有 `buyprice`/`shipmentfee`
- 但 `ProfitServiceImpl.getProfitByLocalData()` 在 amazon-boot **内部**，未通过 `AmazonClientOneFeign` 暴露；广告模块调不到
- 利润口径（含不含头程/FBA/佣金、用哪个成本）是业务决策

**需你确认**：利润口径 + 是否同意新增跨模块 Feign 端点，我再做。

### 3.5 P1-4 目标 ACOS 出价 — 无算法基础
广告模块零 `targetAcos` 基础，全仓仅 AI 模块有字面命中。目标值/调整步长/边界保护/灰度策略都需业务规则定义，不宜臆造。**需你给业务规则后再做。**

---

## 四、改动文件清单

**后端（_amazon-adv-boot_）**
- `AmzAdvAuthServiceImpl.java`：P0-3 授权到期邮件 + 节流
- `AmzAdvRemindServiceImpl.java`：P1-1 告警主动触达（注入 Feign/线程池/authService）
- `AdvertKeywordManagerController.java`：P1-2 Excel 导入端点

**前端（wimoor-ui）**
- `advKeywordsApi.js`、`javascript/keyword.js`、`sp/listKeywords.vue`：P1-2 导入 UI

> 注：`git status` 中另有 BaseException/ApiBuildServiceImpl/HttpClientUtil/authadv.vue 等改动，属上一轮 P0-P3 API 加固的未提交累积，非本轮新增。

---

## 五、部署提示

- 需部署：新 adv jar + 前端全量 static（**保留 MOOCY 官网登录页**）
- 无表结构变更、无新依赖
- P0-3/P1-1 邮件推送依赖 admin 的 `sendBoss` 在公司配置了 `boss_email`——**未配置则静默跳过**（异常吞掉），不会报错
- 部署需你明确授权后再执行
