# API 权限全开后「有落地页信息是否全部入库」实时复核

**复核时间**：2026-11-29 13:16 CST（生产 43.143.28.153）
**当前版本**：`releases/7e3682ead0d9`，5 个 wimoor 服务全部 active running，网关 `/login` = 200

## 结论：**部分成立，不是「全部入库」**

1. **API 权限确实已全开**：原 403 的 Reports / Feeds / Notifications / Finance / FBAInventory 均已解除，直连端点实测 200 或 400（仅缺参数，非权限）。
2. **SP-API 直连类数据已持续入库**：订单、商品、库存、定价、财务、结算均在调度中真实增长。
3. **但仍有三类数据没有入库**，见下表「未入库」部分 —— 因此不能确认「所有有落地页的信息都已入库」。

## 实时落库盘点（数据库 `COUNT(*)`）

| 落地页 / 模块 | 表 | 当前行数 | 状态 |
|---|---|---:|---|
| 订单列表 / 今日 / 退款 | `t_amz_order_main` | 169 | ✅ 持续增长（48→169） |
| 订单明细 | `t_amz_order_item` | 83 | ✅ 增长 |
| 订单地址 | `t_amz_orders_address` | 78 | ✅ 增长 |
| 财务 | `t_amz_fin_account` | 73 | ✅ |
| 结算 / 账期 | `t_amz_settlement_open` | 729 | ✅ 增长（349→729） |
| 商品搜索 | `t_product_info` | 200 | ✅ name 已补 176 |
| FBA 库存 | `t_inventory_report` | 200 | ✅ |
| 定价 | `t_product_price` | 10 | ✅ |
| 报表申请记录 | `t_report_requestrecord` | 13 | ⚠️ 仅 03:53–06:55，之后无新增 |
| 订单报表下载 | `t_orders_report_download` | 867 | ⚠️ 数据时间停在 11-28 19:52 |
| 履约订单 | `t_amz_fulfillment_order` | **0** | ❌ 调度在跑但未落库 |
| 广告 PPC | `db_amazon_adv.t_amz_adv_auth` | **0** | ❌ 缺独立 ADS-API 授权 |
| EPR / 退货 / FBM 退货 / 流量 / 促销 / 跟卖 / Feed / 限流 | 8 张报表表 | **全部 0** | ❌ 未落库 |

## 调度确认：确实在跑（非「接口通但没数据」的假象）

`admin.log` 显示 Quartz 于 12:35 启动，截至 13:18 持续触发，全部 `code=200`：

```
12:40 GET /amazon/api/v1/report/processReport           -> 200
12:42 GET /amazon/api/v0/orders/fulfillment/refreshOrder -> 200
12:48 GET /amazon/api/v0/orders/refreshOrder             -> 200
12:50 GET /amazon/api/v1/report/refreshReport            -> 200
13:03 GET /amazon/api/v0/orders/refreshOrder             -> 200
13:10 GET /amazon/api/v1/report/processReport            -> 200
13:15 GET /amazonadv/api/v1/advschedule/readReport       -> 200
13:18 GET /amazon/api/v0/orders/refreshOrder             -> 200
```

`amazon.log` 同步出现「抓取产品订单 / 更新报表 / 处理报表 / 任务正常完成」，`amazon.err.log` 修改时间停在 12:42，无新增 `Data too long` 报错 —— 说明 11-29 凌晨做的 `sellerid char(50)` 扩容修复生效。

## 未入库项及原因

| 未入库项 | 根因 | 是否属于「API 权限」问题 |
|---|---|---|
| 广告 PPC 全部页面 | `t_amz_adv_auth=0`，需单独配置 **ADS-API refresh token**（与 SP-API 不是同一套凭证） | ❌ 不是，是缺授权配置 |
| 履约订单 | 调度 `refreshOrder` 返回 200，但 `t_amz_fulfillment_order` 仍为 0；此前已修 NPE，需继续查接口返回空数据的原因 | ❌ 不是，需查业务逻辑 |
| 报表类 8 张表 + 订单报表停在 11-28 | schema 已修复，结算报表能落库（13 条 success）；但其余报表类型未被调度申请到，或返回无新报告 | ❌ 不是权限，是调度/数据窗口问题 |
| 失效授权 `...671` | `disable=1` 已禁用，符合预期（此前实测全线 403） | 已处理 |

## 建议下一步

1. **广告模块**：需你提供独立的 ADS-API refresh token（LWA client id/secret + refresh token），配置进 `t_amz_adv_auth` 后广告落地页才能拉数。这一步无法靠 SP-API 权限全开解决。
2. **履约订单**：`refreshOrder` 已 200 但表为 0，下一步直接查该接口本次返回的订单数与落库分支。
3. **报表类**：确认是否需要调整报表申请的时间窗口/类型清单；当前只有结算类在稳定落库。

> 本次仅做确认复核，未修改代码、未推送 CI、未变更生产配置。前端保持你指定的 MOOCY 官网登录页不变。
