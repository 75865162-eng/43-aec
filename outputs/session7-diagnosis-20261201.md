# 7日访问量/转化率数据对不上 —— 诊断报告（2026-12-01）

## 一、现象
商品分析页 `/amazon/sale/listing` 的"7日访问量|转化率"列：674 个商品中绝大多数显示 `-|0%`，仅极少数显示有效值（如 `145|12.41%`）。

## 二、数据链路（自上而下）
1. **前端展示**：`table.vue` 读 `scope.row.sessions | sessionrate`，来自商品列表 API。
2. **字段来源**：`ProductInfoMapper.xml` 关联 `t_product_in_ses.session_day7 (sessions)` / `session_rate7 (sessionrate)`。
3. **汇总计算**：`ProductInOptMapper.xml#updateBySessionRpt` 从 `t_amz_product_pageviews` 汇总：
   - 窗口：`byday >= curdate()-9 AND byday < curdate()-2`（即 `[11-22, 11-29)`）
   - 汇总：`sum(Sessions)`、`sum(Units_Ordered)`
   - 转化率：`session_rate7 = unitsOrdered / sessions`
   - join key：`v.sku = i.asin`（pageviews 的 sku 列实际存 ASIN，此前已修复）
4. **原始数据入库**：亚马逊 `GET_SALES_AND_TRAFFIC_REPORT` 报表 → 下载解析 → `t_amz_product_pageviews_download` → `refreshDownload` 转库到 `t_amz_product_pageviews`。

## 三、根因（实测数据，核心是"数据列语义漂移"）

### 第 1 层：汇总源表数据稀疏 + 窗口边界（直接原因）
- `t_product_in_ses`：2585 行，**仅 67 行 session_day7 有值**。
- `t_amz_product_pageviews`：全表仅 **91 个 SKU、2 天数据**（11-22 的 53 行 + 11-29 的 39 行）。
- 汇总窗口 `[curdate()-9, curdate()-2)` = `[11-22, 11-29)`，11-29 那 39 行因边界 `< 11-29` 被排除，窗口内只有 11-22 的 53 行。
- 结果：674 个商品里只有极少数能算出访问量，其余全是 `-|0%`。

### 第 2 层：pageviews.sku 列语义漂移（真正根因）
实测两批数据的 `sku` 列存的内容**完全不同**：
| 批次 | `sku` 列存 | ASIN 在哪 | 汇总 `v.sku=i.asin` |
| --- | --- | --- | --- |
| 11-22 老数据 | **ASIN**（B071DVKYNT） | sku 列自身 | ✅ 匹配 67 个 |
| 11-29 新数据 | **SKU**（MO201、M13-CBL-UN2） | `child_asin` 列 | ❌ 匹配 0 个 |

- 汇总 SQL `updateBySessionRpt` 固定按 `v.sku = i.asin` join。11-29 新数据 sku 存的是 SKU，导致**一行都匹配不上**。
- 实测：11-29 的 39 行按 `child_asin=i.asin` 可匹配 **117 个商品**，child_asin 100% 非空 —— 数据本身是对的，只是 ASIN 落错了列。
- **引入点**：`treatResponse` 里 `sku = itemjson.getString("sku")`。亚马逊报表新增 `sku` 字段后，代码从原来的 fallback `sku=childAsin`（存 ASIN）变成直接用 SKU 值，与下游汇总约定不一致。

### 第 3 层：报表落库日期错位（次要）
- 报表 startDate=11-30 的数据，落库 day=11-29（`reportSpecification.dataStartTime` 为 UTC 日界）。
- `refreshDownload` 的"待处理订单报表跳过"门槛（用户已决定本次不修）。

### 第 4 层：转化率随访问量一起失效
- 转化率 = `unitsOrdered / sessions`，sessions 匹配不上则显示 0% 或 `-`。
- 少数有值的商品（如 `145|12.41%`）是 11-22 老数据里 sku=ASIN 恰好匹配上的，算法本身无误。

## 四、结论
- **不是算法/口径算错**：窗口、公式、汇总 join 条件（`v.sku=i.asin`）均属既定口径，本次不动。
- **是数据落列错位**：亚马逊报表新增 sku 字段后，ASIN 落到了 `child_asin` 列而 `sku` 列存了 SKU，与汇总约定（sku 列=ASIN）不一致，导致新数据匹配不上。叠加数据稀疏和窗口边界，造成大面积 `-|0%`。

## 五、修复规划（用户已拍板：补数据 + 修链路 + 部署；跳过逻辑不修）

| 步骤 | 动作 | 是否改口径 | 授权要求 |
| --- | --- | --- | --- |
| 1 | 修 `treatResponse`：让 ASIN 稳定写入 `sku` 列（优先 childAsin→parentAsin，sku 仅作兜底），恢复与汇总 SQL 的约定 | 否（修数据源头，不动汇总） | commit/push + 部署 |
| 2 | 数据修复：把已落库的 11-29 数据按 `child_asin` 回填 `sku`（UPDATE），使历史数据也能匹配 | 否（数据订正） | 生产数据写 |
| 3 | 触发 `refreshDownload` + `refreshSummary` 重算 `t_product_in_ses` | 否 | 生产数据写 |
| 4 | 前端逐页验证 7日访问量/转化率显示，与库对照 | 否 | 只读 |

> 不修项：`refreshDownload` 的"5 分钟门槛"与"待处理订单报表跳过"逻辑，按用户决定保持原样；本次补数用手动执行绕过。日期错位（startDate=11-30→day=11-29）属亚马逊报表 UTC 日界定义，改动风险高且与口径相关，本次不动。
