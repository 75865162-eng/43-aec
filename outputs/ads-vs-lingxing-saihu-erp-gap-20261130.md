# 广告模块对标领星 / 赛狐成熟 ERP — 升级优化差距报告

> 日期：2026-11-30　性质：**只读审查，未改任何代码**
> 证据口径：系统侧全部基于实际代码勘察（文件:行号），可用 `grep`/`Read` 复核；标尺侧是对领星、赛狐这类成熟跨境 ERP 广告模块**公开通行能力的归纳**，属行业参照系，非逐条实测。两者严格分开陈述。

---

## 一句话结论

当前广告模块的定位是**「亚马逊广告 API 的同步与管理层」**，而领星/赛狐是**「广告运营决策工作台」**。数据取数层已经做得扎实（维度全、报表稳、API 健壮性已加固），但**自动化闭环几乎空白、经营决策（利润）缺失、若干功能是有入口无实现的空桩**。差距不在"取数"，而在"用数做运营"。

---

## 二、能力分层对标总览

| 能力层 | 成熟 ERP 标尺 | 本系统现状 | 差距 |
|---|---|---|---|
| L1 数据基础 | 多平台多维报表、明细+聚合、趋势对比 | SP/SB/SD × 8 类维度、日粒度、趋势、Excel 导出齐备 | ✅ 基本具备 |
| L2 运营效率 | 批量增删改、Excel 导入导出、操作审计 | 批量 API 有、审计较完整、**Excel 导入无** | ⚠️ 半具备 |
| L3 自动化 | 规则引擎自动调价/预算/否词/拓词、分时策略 | 规则仅 API 透传、自研提醒只打标、**分时策略是空桩** | ❌ 核心短板 |
| L4 智能出价 | 目标 ACOS 出价、动态竞价、建议出价 | 仅建议出价、动态竞价字段透传，**无目标 ACOS** | ❌ 缺失 |
| L5 经营决策 | 广告花费摊 SKU 利润、广告/自然单归因、盈利看板 | 有归因指标、未关联真实订单、**无利润分摊** | ❌ 缺失 |
| L6 平台与工程 | 多平台、权限隔离、预警推送、健壮性 | 仅 Amazon 单平台、租户隔离有、**无权限校验/推送** | ⚠️ 半具备 |

---

## 三、逐项对标详情

### 1. 广告数据看板 / 报表维度 — ✅ 已具备（相对强项）

- **系统现状**：报表类型由 DB 配置驱动，覆盖 `Campaign / Campaign-placement / Targeting-Keyword / Search term-Keyword / Advertised product / Purchased product / Targeting-ProductTarget / Search term-ProductTarget` 八类，SP/SB/SD 全覆盖；有日粒度聚合、时间趋势端点、Excel 导出。
  - 证据：`report/service/impl/AmzAdvReportServiceImpl.java:100-112,161-206,209-278`；`mapper/sp/AmzAdvReportKeywordsMapper.xml:147-159`（`dateType=='daily'` 聚合）；`controller/AdvertReportController.java:304-311`（`getsumproduct` 返回 `summary/ordersummary/chartdata`）。
- **成熟 ERP 标尺**：额外提供曝光级明细、独立受众（Audience）报表、跨店铺横向对比、自定义看板。
- **差距**：受众维度无独立报表（唯一痕迹是 `mapper/sd/AmzAdvCampaignsSDMapper.xml:60` 把 tactic `T00030` 显示为 `Audiences`）；报表偏聚合，无曝光级明细。**属增强，非缺陷。**

### 2. 自动化规则 — ❌ 核心短板（有入口无闭环）

- **系统现状（三类问题）**：
  1. **规则仅 API 透传**：`AmzAdvCampOptimizationRulesServiceImpl.java:32-72`、`AmzAdvBiddingRulesServiceImpl.java:85-121` 只是把亚马逊 `/sp/rules/*` 的增删改查转发，无本地 ACOS/ROAS 判定与改价执行。
  2. **自研阈值提醒只打标不执行**：`AmzAdvRemindServiceImpl.java:157-198` 支持 `clicks/cost/acos/cr/ctr/impressions` 条件，`:300-383` 比较后只调用 `updateRemindIswarn/Isnotwarn`（打 `iswarn` 标记），**不触发任何调价/调预算/暂停动作**。
  3. **分时策略是纯空桩**：执行器 `AmzAdvTimeTaskHandlerServiceImpl.java:77-247` 本来能改预算/竞价/状态，但调度注册 `AdvSchedulePlanServiceImpl.java:72-82 saveMyTimeTask()` **空实现直接 `return temp(0)`**；Controller `AdvertScheduleManageController.java:33-71 addplan()` **只把参数拼进 Map 就 `return "SUCESS"`**，`getSchedulePlan` 返回空 PageList。我已在源码逐行核验。
- **成熟 ERP 标尺**：规则引擎（条件→动作）自动跑，支持按 ACOS/ROAS/CPC/花费/订单量触发调价、调预算、启停、加否定词、拓词，分时策略真正生效。
- **差距**：这是成熟 ERP 广告模块的**核心竞争力**，本系统几乎全缺。自动加否定词/自动拓词执行体未发现（否定词仅手工 CRUD，拓词仅 `IAmzAdvRecommendationsService.java:52-70` 推荐查询）。

### 3. 智能出价 — ❌ 缺失

- **系统现状**：有"建议出价"查询（`AmzAdvBidReCommendServiceImpl.java:38-51,53-82,137-205` 取 `suggestedBid`）；动态竞价仅字段透传（`AmzAdvCampaignServiceImpl.java:210-211`）；**目标 ACOS 出价/自研竞价策略未发现**（`targetAcos` 零命中）。
- **成熟 ERP 标尺**：目标 ACOS/ROAS 智能出价、按利润反推出价上限、竞价建议批量应用。
- **差距**：属于算法型能力，需业务规则+数据积累，不是单纯补接口。

### 4. 归因与利润 — ❌ 缺失（成熟 ERP 的关键卖点）

- **系统现状**：有归因指标计算——`mapper/common/ProductAdvertReportMapper.xml:79-95` 按 sku 关联 `rpt2_productads`/`attributed`/`attributed_same`，区分 `sameOrder/otherOrder`；`:19-23,50-77` 算 ACOS/ROAS/CPC/CTR/CR。但归因**未关联真实订单 ID**；**广告花费摊到 SKU 利润未发现**——`AmazonGroup.java:24-25` 仅存 `profitcfgid` 配置 ID，无任何利润计算代码。
- **成熟 ERP 标尺**：广告花费按归因订单摊到 SKU/Orders 净利，输出"广告后利润""盈亏平衡 ACOS"，指导出价与选品。
- **差距**：这是领星/赛狐区别于"纯广告管理工具"的核心。补齐需打通广告花费 ↔ 订单 ↔ 成本/费用数据链。

### 5. 批量运营 — ⚠️ 半具备

- **系统现状**：批量增删改有且真实调用 API——`AdvertKeywordManagerController.java:75,94,115`、`AmzAdvKeywordsServiceImpl.java:290-315`（循环组装 JSONArray 一次 `amzAdvPut`）；导出有（`AdvertReportController.java:96-151` + Snapshot/Exports）。
- **成熟 ERP 标尺**：Excel 模板导入/批量上传、批量改价改预算、跨店铺批量复制广告结构。
- **差距**：**Excel 导入未发现**（全仓库无 `MultipartFile`、无 import 端点）。运营批量改几千词仍不便。

### 6. 多平台 / 多店铺 — ⚠️ 仅 Amazon 单平台

- **系统现状**：`CampaignType.java:3-10` 仅 `sp/hsa/sb/sd/all/sponsoredBrands`；`tiktok|temu` 零命中。多店铺靠 profile 切换，Amazon 内部多站点/区域支持完整。
- **成熟 ERP 标尺**：Amazon + TikTok Shop + Temu + 独立站广告统一管理。
- **差距**：多平台是**新业务线**（需各自授权体系/API/数据模型），不是"优化"。

### 7. 多租户 / 权限 / 审计 — ⚠️ 隔离有、权限缺、审计完整

- **系统现状**：租户隔离靠 `UserInfoFilter.java:26-32` 注入 + 各 Controller 取 `companyid` 作 `shopid` 过滤（如 `mapper/report/AmzAdvSumProductAdsMapper.xml:41`）；审计较完整（`AmzAdvOperateLogServiceImpl.java:45-60,292-562` 记录 campaign/adgroup/keyword/target/negative/productAds 的 before/after JSON）；**模块级权限校验未发现**（无 `@RequiresPermissions/@PreAuthorize`，`AdminClientOneFeignManager.java:54-56 getUserRoleById` 定义但零调用）。
- **成熟 ERP 标尺**：广告模块细粒度角色权限（查看/编辑/调价/审批分离）、敏感操作二次确认。
- **差距**：权限校验缺失是**真实工程风险**（任何登录用户可操作广告），应优先补。

### 8. 预警 / 通知 — ⚠️ 检测有、推送无

- **系统现状**：阈值提醒与 ACOS 恶化检测有（`AmzAdvRemindServiceImpl.java:300-383`、`mapper/sp/AmzAdvReportKeywordsMapper.xml:188-212,615-636`）；但**推送未发现**——授权过期仅 `System.err.println("[ADV-TOKEN-EXPIRY-WARN]...")`（`AmzAdvAuthServiceImpl.java:259-264`，本轮 P1 加的）；报表失败仅写 DB（`AmzAdvReportHandlerServiceImpl.java:284-297`）；邮件 `sendBoss(SysEmailDTO)`（`AdminClientOneFeignManager.java:66-68`）定义但零调用。
- **成熟 ERP 标尺**：预算超支、ACOS 异常、授权过期、报表失败 → 邮件/站内信/钉钉推送。
- **差距**：告警沉在库里没人看，等于没告警。

---

## 四、按优先级建议（供拍板）

> 判断原则：**生产级 = 稳定可靠 + 核心运营闭环**，不是功能堆砌。P0 是"有入口却不能用/有风险"，P1 才是"拉开与纯工具差距"的成熟 ERP 能力。

### P0 — 缺陷级（建议立即处理，改动可控）

| 项 | 问题 | 建议 |
|---|---|---|
| 分时策略空桩 | `addplan` 只拼 Map 返回 SUCESS、`saveMyTimeTask` 空实现；前端有入口，用户以为设了实际没生效 | **二选一**：①补全调度注册（复用已有 `AmzAdvTimeTaskHandlerServiceImpl` 执行器）②若暂不做，前端隐藏入口，避免误导 |
| 模块级权限校验 | 无 `@RequiresPermissions`，任何登录用户可改广告 | 在写接口补权限拦截（复用 ERP 既有权限体系，非新造） |
| 预警推送 | 授权过期只打控制台日志、报表失败只写库 | 接入已有 `sendBoss`/站内信，至少覆盖"授权过期+报表失败" |

### P1 — 成熟 ERP 核心竞争力（分批做，需需求确认）

| 项 | 价值 | 实现要点 |
|---|---|---|
| 自动化规则闭环 | 最高——把"打标提醒"升级为"自动执行调价/预算/启停/否词" | 在 `AmzAdvRemindServiceImpl` 判定后接执行动作，复用已有批量 API |
| 广告花费摊 SKU 利润 | 高——选品/出价决策闭环 | 打通广告花费 ↔ 归因订单 ↔ 成本，输出盈亏平衡 ACOS |
| 目标 ACOS 出价 | 高但需算法 | 基于历史 ACOS 反推出价，需规则与灰度 |
| Excel 批量导入 | 中——运营效率 | 模板上传 + 校验 + 复用批量 API |

### P2 — 能力扩展（非当前必需，明确需求再做）

- 多平台接入（TikTok/Temu）：新业务线，需各自凭证/API/数据模型。
- 受众报表、曝光级明细、跨店对比：数据增强。
- Reporting v1 跨产品口径、Marketing Stream v2 准实时：需 AWS SNS/SQS/S3 基础设施，当前无准实时需求。

---

## 五、务实路线图建议

1. **第一步（P0）**：修掉"假的"功能（分时策略空桩）+ 补权限 + 通告警 —— 这是"生产级"的底线，改动小、风险可控。
2. **第二步（P1 选 1-2 项）**：优先做**自动化规则闭环**和**广告利润分摊**——这两项是领星/赛狐真正拉开差距的地方。
3. **第三步（P2）**：多平台 / 准实时 / 智能算法，按明确业务需求和外部资源启动，不盲目堆代码。

> 本轮为只读对标审查，未修改任何代码、未部署。上一轮 P0-P3 的 API 健壮性加固（重试/限流/401续期/token rotation）仍待你授权部署。需要我从 P0 开始动手，请明确指示到哪一档。
