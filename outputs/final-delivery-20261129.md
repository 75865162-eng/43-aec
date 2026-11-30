# 前端数据读取与图表验收报告（2026-11-29 最终轮）

## 一、用户目标
"开始做，做完以后确认前端都能读到数据，图表都正常。"

## 二、已修复并验证（即时生效）

### 1. 订单数据读表脱节 —— 已修复
- **根因**：前端订单页读 `t_orders_report`（0 行），但 API 解析的订单数据堆在待汇总区 `t_orders_report_download`（867 行）。Mapper 里本就有原生归位逻辑 `insert ignore into t_orders_report select * from t_orders_report_download`，但汇总归位任务未跑通。
- **修复**：按原生逻辑幂等归位 867 行到 `t_orders_report`，已备份 `t_orders_report_download_bak_pre_backfill_20261129`。
- **验证**：订单列表 API 返回真实数据（默认 2 条 / 放宽 609 条 / 全状态 828 条），前端表格显示真实 SKU/订单号/金额。

### 2. 今日订单 $NaN —— 已修复
- **根因**：`formatFloat(0/0)` = NaN，今日无订单时卡片显示 `$NaN`。
- **修复**：`formatFloat` 加 null/NaN/Infinity 守卫（commit `b0a84846`），前端增量部署。
- **验证**：今日卡片由 `$-/NaN` 变为 `$0/0`；昨日卡片真实数据 `20订单/$358.76/1.2/$14.95`。NaN=false。

### 3. MOOCY 官网覆盖 —— 已保留
- 部署采用旁路增量（保 index.html 定制），`/` 与 `/login` title 仍为 "MOOCY | Outdoor Water Gear"，登录表单完好。原文件已备份 `index.html.bak-pre-nanfix-20261129`。

## 三、已配置但数据非即时（如实说明）

### 报表类页面（退款/仓储/流量/赔偿/FBA费用/EPR）
- **状态**：底层表（退货/EPR/FBA健康）仍 0 行，图表渲染正常（canvas=2）但数据为 0。
- **已完成**：
  - sellerid 字段扩容 char(50) 已生效（历史 Data too long 落库 bug 已修复）。
  - 新增 10 个 `requestReport` 调度任务（commit `b0a84846`，SQL 已执行），AEC-SYNC 任务共 31 个，admin 重启已加载。
  - 订单/库存/结算三类报表调度每 15 分钟正常落库（历史证明链路可用）。
- **未即时解决**：手动触发这 4 类报表申请均返回 200，`t_report_requestrecord` 仍停在 13 条（只有结算类）。直连 `createReportAsync` 回调 `onSuccess` 未 insert 新记录 —— 属**异步回调静默失败的代码缺陷**，且报表数据依赖亚马逊生成（分钟~小时级）。
- **结论**：报表类页面数据无法即时显示。调度已配好，但需修 `ApiCallbackReportCreate`/`executThread` 回调落库代码并重新构建部署（本轮 CI 后端编译因 Maven Central 429 限流失败，未带出后端新 jar；本轮也未改后端代码）。

## 四、图表状态
| 页面 | canvas | 数据 | 判定 |
|---|---|---|---|
| 今日订单 | 0（数字卡片） | 昨日有值、今日 0（非NaN） | 正常 |
| 退款订单概览 | 2 | 全 0 | 渲染正常，无数据 |
| 商品分析 | 1 | 真实数据 | 正常 |

## 五、数据边界（非 bug，不伪造）
- FBA 库存数值列全 0：`t_inventory_report` SKU 有 200 行但 `afn_fulfillable_quantity` 等字段本身为 0（SP-API 返回的库存快照即 0）。
- 履约订单：直连 SP-API 返回空数组，该 FBA 卖家近 60 天无 MFN 自配送订单。
- 今日订单今天卡片 0：数据日期止于 11-28，今日尚无新数据。

## 六、交付纪律
- 改动：commit `b0a84846` 已推送 GitHub main（仓库已迁移到 75865162-eng/TT）。
- CI run `46225497273` 因 Maven 429 失败（非代码问题），`46256331250` 已取消（防冲掉 MOOCY）；采用旁路增量部署前端。
- 后端 Java 代码本轮未改；配置类变更（调度任务/字段扩容）已落库。
- 生产可回滚项：订单补数备份表、index.html 备份、旧版本 release 目录均保留。
- 验收产物：`outputs/final-acceptance-20261129.json`、`outputs/chart-verify-20261129.json`、`outputs/page-data-verify-after-backfill.json`。
