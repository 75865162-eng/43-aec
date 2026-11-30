# sellerid 修复执行与报表链路复核报告（2026-11-29）

## 一、已执行：sellerid 断裂修复（真 bug，已修复并验证）

### 修复动作
1. **备份**：`t_amazonseller_market_bak_pre_fix_20261129`（8 行，修复前原样）。
2. **首选方案失败**：调用系统原生端点 `GET /amazon/api/v1/amazonSellerMarket/refreshMarketByAuth?authid=2126376047930757122` 返回 `{"code":200,"msg":"一切ok"}`，但市场表零变化、`err.log` 无新异常（mtime 停在 14:20）——**端点内部静默失败**，controller 无条件报成功，不可靠。
3. **改用等价 SQL**（已备份、无外键引用、`sellerid char(30)` 容量够）：
   ```sql
   UPDATE t_amazonseller_market
   SET sellerid='A15ERE5CU8QFV0'
   WHERE sellerid='AUTO_102184196314759643_NA';  -- ROW_COUNT()=8
   ```

### 修复验证
| 项 | 修复前 | 修复后 |
|---|---|---:|
| 市场表 sellerid | AUTO_102184196314759643_NA（8 行） | A15ERE5CU8QFV0（8 行） |
| `findbyauth` JOIN（mapper 原 SQL） | 0 行 | **4 行** |
| 例外 | — | 另 4 站点因 `t_marketplace.accessKey=NULL` 被过滤（基础数据不全，含 CA/MX/DE/ES） |

通过的 4 站点：US(ATVPDKIKX0DER)、A2EUQ1WTGCTBG2(UK)、A2Q3Y263D00KWC(?)、A1AM78C64UM0Y8(MX)。

## 二、复核：配置好 API 后报表是否入库

### 直连 SP-API 验证（凭证/权限正常）
| 报表类型 | 直连 createReport 结果 |
|---|---|
| 订单 GET_FLAT_FILE_ALL_ORDERS... | **202 + reportId** ✅ |
| 商品 Listing GET_MERCHANT_LISTINGS... | **202 + reportId** ✅ |
| FBA 库存 GET_FBA_MYI_UNSUPPRESSED... | **202 + reportId** ✅ |
| 结算 GET_V2_SETTLEMENT... | 400（当天已申请，频次限制） |

**结论：SP-API 权限全开，报表申请能力正常**（部分类型受亚马逊每日频次限制返回 400，属业务规则）。

### 系统链路实测（报表仍不入库）
- 用系统 3 种接口申请（`/requestReport/{type}`、`/requestReportIgnore/{type}`、`/requestReportParamAuth`）：均返回 `code=200`，controller 日志确认收到。
- 但 `t_report_requestrecord` 始终 **13 条**（停在 03:53–06:55），`t_amz_api_timelimit_seller_request` 仍 **0 行**。
- 直连成功创建的 3 个 report 也未被系统 `processReport` 拉回（系统只处理已存在的记录，不主动拉新列表）。

### 系统侧根因链（代码层，均已定位）
1. `ReportServiceImpl.callCreateAPI` 用 `createReportAsync` 异步回调：
   - `onSuccess` → `createRecordRequest` insert 记录；
   - `onFailure`（含 400）→ 只记限流，**静默无日志**。
2. 两种回调均未触发 → 说明 `createReportAsync` 未真正执行。
3. `HandlerReportServiceImpl.requestReport` → `executThread(runnables,"requestReport")`：
   - `AmazonAuthorityServiceImpl:228-233` 的 `tryNumber>1 && <3` 逻辑会**跳过第 2/3 次同名调用**；
   - 计数清除依赖监控线程 `startTimeMap.isEmpty()`，任务卡住时 `runMap` 不清除。
4. 综合判断：报表申请被系统的并发跳过逻辑 + 异步回调静默失败挡住，属**代码缺陷**，非配置/权限/schema 问题。

## 三、履约订单（前一轮已确认）
直连 `listAllFulfillmentOrders` 返回 HTTP 200 + 空数组，该 FBA 卖家近 60 天无 MFN 自配送订单——**数据边界，无需修复**。

## 四、当前结论
- ✅ sellerid 断裂（真 bug）已修复并验证，市场表 JOIN 恢复。
- ✅ SP-API 权限全开、报表申请能力正常（直连 202）。
- ❌ 系统报表链路仍不入库：需改代码（`executThread` 跳过逻辑 / 异步回调可观测性）并重新构建部署，属于代码变更，超出"配置即入库"范畴。

## 五、纪律
- 本次仅改市场表 8 行 sellerid（已备份、可回滚），未推 CI、未改代码。
- 前端保持指定的 MOOCY 官网登录页。
- 报表代码修复需用户明确授权后再进行。
