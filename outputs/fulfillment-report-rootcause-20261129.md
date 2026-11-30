# 履约订单 + 报表类未落库 —— 根因诊断报告

**诊断时间**：2026-11-29 14:47–15:00 CST
**承接**：上一轮确认报告（API 权限全开后，仍有 3 类数据未落库）；用户指示「广告跳过，其他的继续」

## 一、履约订单（t_amz_fulfillment_order = 0）—— 结论：数据边界，非故障

### 证据链
1. **调度确实在跑**：`AEC-SYNC-FULFILLMENT` 每 30min 触发 `/fulfillment/refreshOrder`，返回 `code=200`。
2. **授权正常**：有效授权 `2126376047930757122`（sellerid=A15ERE5CU8QFV0，region=NA/us-east-1，disable=0）。
3. **直连 SP-API 实测**（用该授权的 refresh_token 拿 token，签名/非签名两次）：
   ```
   GET /fba/outbound/2020-07-01/fulfillmentOrders?createdAfter=<近60天>
   → HTTP 200  {"payload":{"fulfillmentOrders":[]}}
   ```
   **亚马逊返回空数组** —— 这个卖家近 60 天没有 Fulfillment Outbound（MFN 卖家自配送）订单。
4. **系统内部异常**：`amazon.err.log` 里 `listAllFulfillmentOrders` 抛 `ApiException`，但 body 为空；由于异常被 `try-catch` 吞掉、controller 无条件 return success，所以 code=200 是假象。

### 结论
- 履约表为 0 是**真实的数据边界**：该账号是 FBA 卖家，没有 MFN 履约订单，拉回来也是 0 条。
- **不是**权限问题、**不是** schema 问题、**不是**代码逻辑缺陷。
- 唯一可优化点：`getFulfillmentOrders` 吞异常且 code=200 掩盖失败，应改为记录错误状态便于监控 —— 但即便修了，数据仍是 0。属低优先级可观测性改进，不影响入库结果。

## 二、报表类（8 张表 = 0）—— 结论：缺调度申请任务，配置层可补

### 证据链
1. **代码与配置齐全**：`t_amz_report_request_type` 配了 35 种报表类型，每种都有对应 `bean` 处理类（FBA费用/退货/流量/促销/FBM退货/EPR/赔偿/跟卖……全都在）。
2. **落地表齐全**：8 张报表落地表结构都在。
3. **链路已验证可用**：结算报表走同一链路已落库 729 行，订单报表 867 行。
4. **配置缺口**：生产调度表 `t_sys_quartz_task` 里只有 **3 个 requestReport 任务**：
   ```
   254  AEC-SYNC-REQ-ORDER       0 0 5 * * ?   requestReport/OrdersByOrderDateReport
   255  AEC-SYNC-REQ-INVENTORY   0 5 5 * * ?   requestReport/InventoryReport
   256  AEC-SYNC-REQ-SETTLEMENT  0 10 5 * * ?  requestReport/SettlementReport
   ```
   其它报表类型没有申请任务。报表请求记录实测只有 3 类（`GET_FLAT_FILE_ALL_ORDERS...`1、`GET_V2_SETTLEMENT...`11、`GET_FBA_STORAGE_FEE...`CANCELLED 1）。

5. **更深的技术根因（决定性）**：手动申请 FbaFeeReport/FBAReturnsReport/Traffic 三种报表，接口均返回 `code=200`、日志确认 controller 收到（15:00:02），但**6 分钟后 t_report_requestrecord 无任何新增、err.log 也无新异常**。逐层追查 `MarketplaceMapper.findbyauth`：
   ```sql
   from t_marketplace m
   left join t_amazonseller_market s on m.marketplaceId=s.marketplace_id
   left join t_amazon_auth a on a.sellerid=s.sellerid
   where a.id=#{id} and accessKey is not null and s.disable=false
   ```
   实测该 JOIN 返回 **0 行**，断在 `a.sellerid = s.sellerid`：
   - `t_amazon_auth.sellerid` = `A15ERE5CU8QFV0`（14字符，opttime 2026-11-28 22:51:31）
   - `t_amazonseller_market.sellerid` = `AUTO_102184196314759643_NA`（26字符，8 个站点全是）
   - 而报表记录表里历史 sellerid 全是 `AUTO_..._NA`
   → **授权表的 sellerid 与店铺市场表的 sellerid 不一致，导致 findbyauth 返回空市场列表 → createReport 的 for 循环根本不执行 → 报表申请静默失败（code=200 假象）**。

### 结论
- 报表类为 0 有**两层原因**：
  1. 配置层：只申请了 3 类报表（补调度任务可解决一部分）。
  2. **数据层（决定性）**：`t_amazon_auth.sellerid` 与 `t_amazonseller_market.sellerid` 不匹配，`findbyauth` JOIN 断裂，导致 `createReport` 根本没执行。**不修这个，补再多调度任务也是空跑**。
- 疑点：`t_amazon_auth.sellerid=A15ERE5CU8QFV0` 是 11-28 22:51 写入的（可能是之前"补商品 name / Seller Id 站点"处理时改动），改动方向可能有问题——它切断了报表链路。需核实该字段的正确值应是什么（真实 sellerid 还是 AUTO_ 占位值），再决定修复方式。
- 两者都属于**生产数据库数据变更**，需明确授权后执行，禁止猜测。

## 三、待你拍板的事项

1. **是否补报表调度任务**：补哪些类型（建议先补高频刚需：FBA费用、退货、流量、促销、优惠券、FBM退货、赔偿、EPR），cron 如何安排（建议错峰到凌晨，避开现有 5:00 三任务）。已备好幂等脚本 `deploy/wimoor-p0/mysql-init/10-add-report-request-tasks.sql`（11 个任务，ename 均已核对表内真实值）。
2. **履约订单**：数据本身为空，是否只需加错误可观测性（记录失败状态），不追求「造数据」。
3. **广告**：按指示跳过。
