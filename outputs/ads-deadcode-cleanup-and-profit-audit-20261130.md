# 广告模块死代码清理 + 利润公式核实（2026-11-30）

## 一、你确认的 4 点处理结果

| # | 你的指示 | 处理 |
|---|---|---|
| 1 | 盘查死代码都删除 | ✅ 已删分时策略整套死代码 + 3 处桩方法，编译通过 |
| 2 | 能看到就能改，不设单独权限 | ✅ 取消 P0-2 权限改造（本就没加任何权限代码，广告接口走网关默认放行，符合你的判断） |
| 3 | 好（认可告警主动触达） | ✅ 上一轮已完成（P0-3 授权到期邮件 + P1-1 阈值命中邮件），无需改动 |
| 4 | 利润计算口径 原代码没有公式吗？ | ✅ **核实结论：原代码有完整公式**，我上一轮"没有公式/需拍板口径"的说法有误，特此更正 |

## 二、死代码清理明细

### 2.1 分时策略（前端已废弃，改用亚马逊原生 budgetRules API）
删除文件（13 个）：
- `AdvertScheduleManageController.java`（6 个端点全空桩 `return "SUCESS"`）
- `AdvSchedulePlanServiceImpl.java` / `IAdvSchedulePlanService.java`
- `AmzAdvTimeTaskHandlerServiceImpl.java` / `IAmzAdvTimeTaskHandlerService.java`（`timeTask` 执行器无任何调用点）
- `AmzAdvSchedulePlanData` / `AmzAdvSchedulePlanItem` 两个 POJO + 对应 Mapper + 2 个 XML
- `IAdvSchedulePlanItemService` / `AdvSchedulePlanItemServiceImpl`

联动清理（引用点）：
- `AmzAdvAuthServiceImpl`：删掉停用授权时"清理分时计划"的循环 + 2 个注入 + 2 个 import（保留对提醒的清理，那段有效）
- `AmzAdvRemindServiceImpl`：删掉未使用的 `advSchedulePlanService` 注入、import、注释掉的调用

### 2.2 其他桩方法
- `AmzAdvAdgroupsSDServiceImpl.amzGetSDAdGroupList()` — 空桩 `return null`，连同接口声明一起删（全仓 0 调用）
- `AmzAdvReportHandlerServiceImpl.requestReportThread()` — 返回空 Runnable，全仓 0 调用，删除

### 2.3 保留（有真实调用，未误删）
- `SchedulingConfigController`（`/api/v1/advschedule`）— 报表/快照 Quartz 任务在用（`refreshRemaind`/`readReport`/`readSnapshot` 等），只是路径前缀与死代码相似，与分时策略无关
- `schedule_plan.vue` 及 `advBudgetRuleApi` — 走亚马逊原生 budgetRules，是活跃功能
- `AmzAdvRemindServiceImpl` 的告警通知 — 上一轮新增，有效

### 2.4 验证
后端 `mvn -pl wimoor-amazon-adv/amazon-adv-boot -am -DskipTests compile` → **EXIT=0**。删除后无残留编译引用。

## 三、利润公式核实结论（更正上一轮）

### 3.1 原代码有完整利润公式（不止一套）
- `ProfitServiceImpl.getCostDetail()`（约 L1449）：
  `totalCost = 采购 + 头程 + 其他 + FBA + FBA税 + 佣金 + 比率×售价 + 汇损 + VAT + 关税 + 进口GST + 销售GST + 企业所得税`
  `profit = 售价 - totalCost`；`margin = profit×100/售价`
- 同式见 `getProfitByLocalData` / `getProfitByAmazonData`
- 业务入口 `CalculateProfitServiceImpl.getProfit(ProductInfo, price, auth, dim, cost, profitcfgid)`
- 公式产物 `CostDetail` 已**持久化**到 `t_product_in_profit.costdetail`（JSON），含 `price/profit/marketing/totalCost/margin` 等字段

### 3.2 关键：广告费本来就在公式里
`CostDetail` 有 `marketing`（广告费）和 `marketingRate`（广告费率），公式里 `marketing = marketingRate × price`，`rateFee = sellerrate + costrate` 已含广告费率。
即：**系统一直在算"含预估广告费的利润"**，只是广告费按售价比例预估，不是真实花费。

### 3.3 保本/目标 ACOS
- AI 模块 `Economics.java` 有 `breakEvenAdvertising = price - (totalCost - advertising)` 保本广告费公式；无 targetAcos 公式
- 广告模块 ACOS 均为实际值 `spend / attributedSales`

### 3.4 缺口（真正的增强点，非"没有公式"）
唯一缺口是：**用真实广告花费替换公式里的预估广告费**，并输出"广告后利润 / 盈亏平衡ACOS"。基于已落库的 costdetail 可直接推导：
- 广告前利润 = `price - (totalCost - marketing)`
- 盈亏平衡ACOS = 广告前利润 / price × 100%
- 广告后真实利润 = 广告前利润 - 真实 spend（来自 `t_amz_advert_report_summary.spend`，按 sku 维度）

数据链齐备：`t_amz_advert_report_summary` 有 `sku/spend/totalsales/acos`，可按 sellerid+marketplaceid+sku 与利润数据对齐。

### 3.5 未在本轮实现的原因（如实说明）
该增强需跨 3 模块新增 Feign 能力：
1. `amazon-boot`：新增按 sku 查 `t_product_in_profit.costdetail` 的端点（product_info JOIN product_in_profit）
2. `amazon-api`：新增 Feign 方法
3. `adv-boot`：Manager 调用 + 广告后利润计算端点 + 前端展示

两点现实约束：
- 远端刚更新了 product 模块（10 个提交），本轮按你的顺序先合并远端
- 这属于运营分析能力增强（非缺陷修复），改动面大，应作为独立一轮做实并配套前端，避免半成品

**结论：利润口径无需你拍板——现成公式已在用；要做的只是"真实花费替换预估值"这一步，数据链齐备，可在下一轮按上面 3 步落地。**

## 四、Git 流程（按你指定顺序）
1. 本地改动提交 `904aeac2` → 合并远端 10 个提交（**零文件交集，无冲突**）→ merge `063f15ed`
2. 推 GitHub 成功
3. 部署中发现启动故障，修复后补提交 `d5cae0c3` + 版本号 `f514f4f9`，均已推送
4. 最终本地与 `origin/main` 完全同步（ahead=0, behind=0）

> 注：GitHub 提示仓库已迁移至 `75865162-eng/TT.git`（大写），旧地址 `tt.git` 仍可正常推送。

## 五、部署与验收（43.143.28.153，已完成）

### 5.1 部署内容
- **后端 adv jar**：替换 `jars/amazon-adv-boot.jar`，重启 `wimoor-amazon-adv.service`
- **前端**：全量上传 dist 到 `current/html/`，index.html 已是 MOOCY 版（`<title>MOOCY | Outdoor Water Gear</title>`），MOOCY logo/隐私政策/7 张 canopy 图完整保留
- 部署前均做了备份（`.bak_pre_deadcode_*`、`html_bak_*`）

### 5.2 部署中遇到的启动故障与修复（真实过程，未掩盖）
- **故障 1**：首次部署后服务起不来——`ClassNotFoundException: AmzAdvSchedulePlanData`。
  原因：删除了源码 XML/POJO，但 `target/classes` 里残留孤儿 `mapper/task/*.xml` 被一起打进 jar，MyBatis 加载时找不到类。
  修复：`mvn clean package` 彻底清理残留。
- **故障 2**：clean 后仍起不来——`NoSuchBeanDefinitionException: LocalDiskApiUtil`。
  原因：合并远端后 `common-storage.StorageService` 依赖 `LocalDiskApiUtil`，但 adv 启动类限扫 `com.wimoor.amazon.adv.*`，扫不到 `com.wimoor.common.service.util` 包的 Bean。
  修复：`AmazonAdvApplication` 的 `@ComponentScan` 增加 `com.wimoor.common.service.util`（与 amazon-boot 一致），已提交 `d5cae0c3`。
- 两次故障期间均已立即回滚到备份 jar 恢复服务，最终版本启动成功。

### 5.3 端到端验收结果
| 项 | 结果 |
|---|---|
| adv 服务 | `active (running)`，22:42:06 `Started AmazonAdvApplication`，无异常 |
| Nacos 注册 | `DEFAULT_GROUP@@wimoor-amazon-adv` healthy=true |
| 广告接口（jsessionid 鉴权） | `getRegionByAdvGroup`/`getProfileIdByGroup`/`getAdvSummary` 均 HTTP 200 |
| Excel 导入新端点 | `/advKeywordManager/importKeywords/{profileid}/{campaignType}` 已注册（HTTP 400 参数校验响应，非 404） |
| 前端首页 | `aecob.com` HTTP 200，入口引用新 chunk `authadv-DkTvdBVD.js` HTTP 200 |
| MOOCY 品牌 | 首页/登录页保持 MOOCY，未被 ERP 登录页覆盖 |
