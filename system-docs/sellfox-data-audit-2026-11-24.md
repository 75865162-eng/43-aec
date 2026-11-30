# 赛狐（Sellfox）全页面数据健康审计报告

- **审计时间**：2026-11-24
- **审计方式**：SSH 直连生产服务器，直查生产 PostgreSQL（`amazon_bulk_ad`），并用生产真实代码调用首页 Reader 复现（全程只读，不连外部付费 API）
- **审计范围**：17 个赛狐页面对应的全部底层数据域 + 首页经营看板

## 一、总体结论

1. **所有数据域均正常落库**，NV 店在每张核心表都有大量记录，最新日期普遍在 **2026-11-23 / 11-24**，同步 worker 在线、各资源均有 `done` 记录。数据"没拉回来"的猜测不成立。
2. **发现并修复 1 个真实 bug**：首页经营看板的**店铺销售额排行榜**里，NV店-US 销量 3956 有值，但销售额显示"—"。根因是 SQL 的"全有或全无"逻辑被个别 NULL 行触发。已修复并推送 GitHub（`a39aa067`）。
3. 店铺授权表为空 → owner 账号看全量数据，**不存在权限收窄导致的空数据**。
4. 首页主 KPI 完全正常：销售额 626,353.91 USD、订单 29,530、销量 33,544、覆盖 29 天。

## 二、逐数据域健康明细（生产库真实值）

组织 `cmvmlgplb0000yfvbf9f8ls9g` / 工作区 `default`：

| 数据域 / 表 | 对应页面 | 总行数 | NV店行数 | 最新日期 |
|---|---|---:|---:|---|
| SellfoxSalesDailySnapshot | 销量统计 `/sales` | 280,846 | 32,805 | 2026-11-23 |
| SellfoxProductDailySnapshot | 销售利润 `/performance` | 133,356 | 14,259 | 2026-11-23 |
| SellfoxProfitAggDaily | 利润聚合 `/profit` | 133,356 | — | 2026-11-23 |
| SellfoxOrderSnapshot | 订单列表 `/orders` | 122,480 | 14,364 | 2026-11-23 |
| SellfoxOrderDetail | 订单详情 `/order-detail` | 114,356 | 8,637 | 2026-11-23 |
| SellfoxListingSnapshot | 在线产品 `/listings`,`/products` | 258,042 | 12,678 | 2026-11-23 |
| SellfoxFbaInventorySnapshot | 库存/补货 `/inventory`,`/restock` | 1,283,855 | 77,823 | 2026-11-24 |
| SellfoxFbaShipmentSnapshot | 货件 `/shipments` | 27,890 | 4,271 | 2026-11-24 |
| SellfoxAdsProductDaily | 广告产品 `/ads` | 113,613 | 18,641 | 2026-11-23 |
| SellfoxAdsCampaignDaily | 广告活动 `/ads` | 52,704 | 9,626 | 2026-11-23 |
| SellfoxAdsAdGroupDaily | 广告组 `/ads` | 53,917 | 7,922 | 2026-11-23 |
| SellfoxAdsPlacementDaily | 广告位 `/ads` | 118,990 | 17,383 | 2026-11-23 |
| SellfoxAdsTargetingDaily | 投放 `/ads` | 491,488 | 68,230 | 2026-11-23 |
| SellfoxAdsSearchTermDaily | 搜索词 `/ads` | 146,173 | 24,235 | 2026-11-23 |
| SellfoxApiRecord | 端点数据/财务/采购 `/endpoint-data`,`/finance`,`/purchase` | 5,763,276 | — | 多资源 done |
| SellfoxRestockSnapshot | 补货建议 | 2 | — | 低基数（按需计算） |

各同步资源最近成功时间（`status=done`）：广告 6 类 11-23、库存 11-24 11:43、货件 11-24 03:38、listing 11-23、结算/评论 11-23、采购/类目/供应商 11-19 等，均正常。

## 三、NV 店首页"无销售数据"根因与修复

**现象**：首页店铺排行榜中 NV店-US 销量排第 3（3,956），但销售额列显示"—"。

**根因**：`src/lib/sellfox/dashboard-read.ts` 的 `readRanking` SQL 原用：

```sql
CASE WHEN count(revenueOriginal)=count(*) THEN SUM(revenueOriginal) END AS revenue
```

即"所有行都有金额才汇总，否则整店留空"。生产实测 NV店-US 近 30 天 1,458 行销售里仅 **2 行** `revenueOriginal` 为 NULL（2026-10-30），触发该条件，导致整店销售额被抹成 null。同类受影响：Coco店-US、GG乐器店-CA。

**修复**（仅展示层）：改为对有效值求和，SQL `SUM` 本身忽略 NULL，不伪造缺失值：

```sql
CASE WHEN count(revenueOriginal)>0 THEN SUM(revenueOriginal) END AS revenue
```

聚合写入层（`agg-refresh.ts` / `aggregate-reconcile.ts`）的 `count=count` NULL-preserving 是**对账一致性设计**，保持不变。

**生产库实测验证**（修复后 SQL）：

| 店铺 | 修复前 revenue | 修复后 revenue |
|---|---:|---:|
| NV店-US | null（显示"—"） | **80,091.98** |
| Coco店-US | null | 77,738.00 |
| GG乐器店-US | 141,547.03（无 NULL，不受影响） | 141,547.03 |

## 四、验证

- 针对性单测 6/6、全量单测 **2963/2963** 通过
- typecheck ✓、lint 0 error（13 历史 warning）、ui:guard 无回退
- 新增 2 个单测：锁定"部分金额 NULL 时整店销售额对有效值求和"语义 + 防止 `count=count` 回退
- 已推送 GitHub：`a39aa067`

## 五、待办

- **部署**：本次修复尚未部署到生产（CI 构建进行中，部署为独立 workflow_dispatch 操作）。部署后建议再次打开首页确认 NV店-US 销售额正常显示。
- 观察项（非故障）：`SellfoxRestockSnapshot` 仅 2 行（按需计算低基数）；`order_detail` 最近同步 11-19（分批驱动，频率较低）。
