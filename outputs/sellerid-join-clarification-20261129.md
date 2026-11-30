# sellerid 断裂 —— 厘清报告（修复前调查）

**时间**：2026-11-29 16:40–17:00 CST
**授权**：用户选择「先厘清再修」+「等 sellerid 修好再补调度」
**性质**：全程只读调查，未改任何生产数据、未推 CI

## 一、断裂事实（已实测，确定）

`MarketplaceMapper.findbyauth` 的 SQL：
```sql
from t_marketplace m
left join t_amazonseller_market s on m.marketplaceId=s.marketplace_id
left join t_amazon_auth a on a.sellerid=s.sellerid   -- 断点
where a.id=#{id} and accessKey is not null and s.disable=false
```
- `t_amazon_auth.sellerid` = `A15ERE5CU8QFV0`（14字符，真实 Seller ID）
- `t_amazonseller_market.sellerid` = `AUTO_102184196314759643_NA`（26字符，8站点全是）
- 实测 `a.sellerid=s.sellerid` JOIN **返回 0 行** → `findbyauth` 空 → `createReport` for 循环不执行 → 报表申请静默失败（code=200 假象）。

## 二、来龙去脉（代码 + 数据交叉验证）

1. **`A15ERE5CU8QFV0` 是设计预期的正确值**：`AmazonAuthorityServiceImpl.saveAuth`（本次会话新增逻辑）在 Seller Id 留空时生成 `AUTO_组_区域` 占位值，注释明确「占位值只用于拉站点信息，订单/库存/广告等拉数需补填真实 Seller Id」。用户后来补填了真实值 A15ERE5CU8QFV0（auth.opttime=11-28 22:51:31）。

2. **市场表停留在旧占位值**：`t_amazonseller_market` 8 行 sellerid 仍是 `AUTO_..._NA`，opttime=11-29 03:45（说明凌晨刷新过站点，但写入的是 AUTO_ 值——当时刷新用的 auth 对象 sellerid 仍是占位值）。两表 sellerid 从此不一致。

3. **历史报表记录的 AUTO_ sellerid 来源**：`ApiCallbackReportCreate.onSuccess` → `createRecordRequest` 写的是**申请时闭包里的 auth 对象的 sellerid**。03:53/06:55 那 13 条记录的 `sellerid=AUTO_..._NA` 说明申请时用的是占位值 auth。这与「auth 表 22:51 已是真实值」存在时间差，可能因缓存/刷新时序，但不影响修复决策：**当前两表 sellerid 不一致是确定的事实**。

4. **代码已内置自动修复能力**：
   - `saveAuth` / `updateCredentials` → `safeRefreshMarketAndReport` → `iAmazonSellerMarketService.refreshMarketByAuth(newauth)`
   - `handler()` 按 `sellerid = amazonAuthority.getSellerid()`（真实值）+ marketplaceId 查市场表，**查不到就 insert 新行**（旧 AUTO_ 行不删但无害，因为 JOIN 用真实 sellerid 匹配新行）。
   - 系统原生端点：`GET /amazon/api/v1/amazonSellerMarket/refreshMarketByAuth?authid=...`（前端「刷新站点」按钮同款）。

## 三、结论与推荐修法

**修复方向**：调用 `refreshMarketByAuth?authid=2126376047930757122`，用当前真实 sellerid 从 SP-API 重新拉取站点并重建市场表记录。

- ✅ 只刷新市场表，**不动**授权的 clientId/secret/refreshToken/sellerid 等核心字段
- ✅ 系统原生、幂等（按 sellerid+marketplaceId 查重）
- ✅ 代码逻辑确认会 insert sellerid=A15ERE5CU8QFV0 的新行，JOIN 恢复
- ⚠️ 旧的 AUTO_ 占位行不会自动删除（删除逻辑被注释），但无害

**备选（不推荐）**：手工 SQL 改市场表 8 行 sellerid（改主键，风险高，破坏历史报表记录一致性）。

**修复后验证清单**：
1. `findbyauth` JOIN 返回 8 行（真实 sellerid）
2. 手动申请一种报表 → 3-10 分钟内 `t_report_requestrecord` 新增记录（sellerid=A15ERE5CU8QFV0）
3. 报表回调落库 → 对应落地表行数增长
4. 确认无误后，才补调度任务（10-add-report-request-tasks.sql）

## 四、待用户确认

是否执行 `refreshMarketByAuth?authid=2126376047930757122`（修复 sellerid 断裂的第一步）。这是生产数据变更（重建市场表记录），需明确授权。
