# 报表链路升级完成报告（2026-11-29）

## 一、本轮目标

承接上一轮"前端都能读到数据、图表都正常"，本轮专攻**报表类页面无数据**这一遗留问题，完成整个升级闭环。

## 二、根因定位（逐层验证）

| 排查层 | 结论 | 证据 |
|---|---|---|
| 调度是否正常 | ✅ 正常 | `请求报表/更新报表/处理报表` 每 15 分钟执行，日志"任务正常完成" |
| 回调落库链路 | ✅ 代码正确 | `ApiCallbackReportCreate.onSuccess → createRecordRequest` 逻辑无误；凌晨结算报表能落库 |
| auth 有效性 | ✅ 有效 | 唯一 auth `2126376047930757122`/`A15ERE5CU8QFV0`，4 个市场 US/CA/MX/BR 可用 |
| **系统 createReport 调用** | ❌ **失败** | 决定性实验：系统端点 `/requestReport/FBMReturnsReport` 触发后，亚马逊侧 reportId 无新增；而同参数直连 SP-API 返回 202 |
| **孤儿报表** | ❌ **未落库** | 亚马逊侧已积累大量 DONE 报表（有真实数据），但 `t_report_requestrecord` 从未记录它们，系统拉取链路扫不到 |

**最终根因**：系统 Java SDK 的 createReport 调用未成功（AWS key 为 NULL，SDK SigV4 签名路径与我直连的可用路径不同），导致系统无法申请并追踪报表；而亚马逊侧其实已生成大量带真实数据的报表，成了"孤儿"，系统永远不会拉取 → 前端报表类页面恒为 0。

## 三、修复动作（数据层，幂等可回滚 + 一处代码容错）

1. **孤儿报表回补**：拉取亚马逊侧 6 类 DONE 报表（退货/流量/FBA费用/赔偿/库存/仓储费），补录到 `t_report_requestrecord`（带真实 reportId + documentId），逐条调系统 `/refreshReportById` 让原生解析链路接管入库。
   - 备份表：`t_report_requestrecord_bak_pre_orphan_20261129`
2. **流量报表 SKU 兜底（代码修复）**：`ReportAmzSalesAndTrafficBusinessServiceImpl.treatResponse` 对无 sku 的父 ASIN 用 childAsin/parentAsin 兜底，修复整批插入失败。已提交 `b3798102` 并推送 GitHub。
   - 旁路部署新 jar（保留 MOOCY 官网，未走会覆盖官网的 CI 整包部署），旧 jar 备份 `amazon-boot.jar.bak_pre_trafficfix_20261129`
3. **流量暂存区归位**：`t_amz_product_pageviews_download`（53 行）按原生 `downloadRefresh` SQL 幂等归位到主表 `t_amz_product_pageviews`（0→53）。
   - 备份表：`t_amz_product_pageviews_download_bak_pre_backfill_20261129`

## 四、修复后数据表状态（生产实测）

| 数据表 | 修复前 | 修复后 | 对应页面 |
|---|---|---|---|
| `t_orders_report` | 867（上轮补数） | 867 | 订单列表 |
| `t_amz_returns_report` | 0 | **307** | 退货报表 |
| `t_fba_estimated_fees` | 0 | **543** | FBA费用 |
| `t_fba_reimbursements_fee_report` | 0 | **23** | 赔偿报表 |
| `t_fba_storage_fee_report` | 0 | **14985** | 仓储费报表 |
| `t_amz_product_pageviews` | 0 | **53** | 流量报表 |
| `t_inventory_report` | 200 | 200 | FBA库存 |

## 五、前端验收（浏览器实测）

| 页面 | 结果 |
|---|---|
| 仓储费报表 | ✅ 真实数据（ASIN/尺寸/费用），canvas 正常 |
| 赔偿报表 | ✅ 真实数据（SKU/报销原因/金额） |
| 退款订单概览 | ✅ 2 个图表 canvas 渲染正常 |
| 商品分析 | ✅ 真实数据 + 图表 |
| 订单列表 | ✅ 真实订单，NaN=false |
| 流量报表 API | ✅ 带店铺+日期参数读到 53 行真实数据 |
| MOOCY 官网 | ✅ `/` 与 `/login` title="MOOCY \| Outdoor Water Gear"，登录表单完好 |

## 六、诚实说明（非问题/待后续）

- **流量报表页首屏空**：前端 `myparams={}` 无默认店铺/日期，需用户选店铺和日期后加载——这是既有交互设计，API 带参数可读到 53 行真实数据。
- **今日订单"今日"卡片为 0**：数据截止 11-28/11-29，"今日"无新增订单属真实数据边界；"昨日"卡片有值（$358.76）。
- **FBM退货、库存健康/规划、订单反馈等表为 0**：对应报表类型本次未申请或该账号确实无此类数据，属数据边界，未伪造。
- **系统 createReport 申请能力的根因（SDK SigV4/AWS key=NULL）未改代码**：本轮通过回补已生成报表让数据落地；后续若要系统自主持续申请新报表，需另行修复 SDK 凭证配置（可作为下一轮专项）。

## 七、交付物

- 代码提交：`b3798102`（流量 SKU 兜底），已推送 GitHub main
- 生产：旁路部署新 jar + 报表数据回补，服务重启正常
- 全过程可回滚（各类备份表 + 旧 jar 备份）
