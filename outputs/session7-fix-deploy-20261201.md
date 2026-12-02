# 7日访问量/转化率数据对不上 —— 修复部署报告（2026-12-01）

## 一、现象
商品分析页"7日访问量|转化率"列大面积显示 `-|0%`，仅极少数商品有值。

## 二、根因（修正后最终结论）
**核心：pageviews.sku 列语义漂移 + 数据稀疏**，非算法/口径问题。

1. 汇总 SQL `updateBySessionRpt` 约定 `pageviews.SKU 列 = ASIN`（`v.sku=i.asin`）。
2. 亚马逊报表新增 `sku` 字段后，`treatResponse` 把 SellerSKU（如 MO201）写进 SKU 列，ASIN 落到 `child_asin` 列 → 新数据按 `v.sku=i.asin` 匹配 **0 条**。
   - 实测：11-22 老数据 sku=ASIN（匹配 67 个）；11-29 新数据 sku=SellerSKU（匹配 0 个），按 child_asin 能匹配 117 个。
3. 叠加数据稀疏：pageviews 全表仅 91 个 SKU、2 天数据，窗口 `[curdate()-9,curdate()-2)` 内只有 11-22 一天。
4. 次要：报表落库日期错位（startDate=11-28 → day=11-27，UTC 日界），仍落在窗口内可用。

## 三、修复动作

### 代码（已 commit/push/部署）
- `ReportAmzSalesAndTrafficBusinessServiceImpl.treatResponse`：SKU 列统一优先写 ASIN（childAsin>parentAsin，报表 sku 仅兜底），恢复与汇总 SQL 的约定。
- commit `2f0ae801`，merge 远端 `7fc395ae`/`cec3f85e`（自动补图框架、Listings 状态修复，无文件交集），推送 aec/main：`7fc395ae..e594e8d5`，本地与 aec/main 0 0。
- jar 重打包（238M，含 reportSku 修复 + 远端新类），备份旧 jar `.bak-before-sku-fix-20261201`，原子替换，重启 wimoor-amazon，服务 active，接口就绪。

### 数据（生产写，已执行）
1. 数据订正：主表 39 行 + download 表，`sku=SellerSKU` 回填为 `child_asin`（ASIN），订正后剩余不匹配 0。
2. 历史报表补数：
   - 申请 11-25、11-28 历史流量报表（受 createReport 令牌时区 bug 干扰，11-23/24/26/27 申请未成功创建记录，未强行绕过）。
   - processReport 下载后落库 11-24（48 行）、11-27（65 行），均落在新代码处理的 sku=ASIN 格式（100% 校验通过）。
   - 手动等价 SQL 转库到主表（绕过 refreshDownload 的 5 分钟 + 订单报表跳过门槛，该门槛按用户决定不修）。
3. refreshSummary 重算 t_product_in_ses。

## 四、验证结果
| 指标 | 修复前 | 修复后 |
| --- | --- | --- |
| session_day7 有值行数 | 67 | **314**（正数 312） |
| 窗口内 pageviews SKU | 53 | 覆盖 11-22/24/27 三天 |
| session_rate7 异常值(>1) | — | 0（全部在 [0,1]） |

端到端一致性（商品 08-UIWH-TGL0 / ASIN B0DW91WVR2）：
- 原始明细：11-24 sessions=79/units=16，11-27 sessions=221/units=62 → sum=300/78
- 汇总表 t_product_in_ses：session_day7=300，session_rate7=0.26
- 前端显示：`300|26%` —— 三层完全一致 ✅

## 五、未覆盖与风险
- 窗口内 11-23、11-25、11-26 三天数据未能补入：历史报表申请受 `createReport` 限流令牌时区 bug（MySQL UTC 与 Java GMT+8 时间差）干扰，返回 200 但未创建报表记录。这些天的流量数据缺失，导致部分 ASIN 仍显示 `-|0%`。
- refreshDownload 门槛（5 分钟 + 待处理订单报表跳过）按用户决定未修，日常链路新报表仍可能被卡；本次补数用手动 SQL 绕过。
- 报表落库日期减一天（UTC 日界）未改，属口径相关，本次不动。

## 六、口径核验
统计窗口（curdate()-9 ~ curdate()-2）、汇总公式（unitsOrdered/sessions）、join 条件（v.sku=i.asin）均零改动。
