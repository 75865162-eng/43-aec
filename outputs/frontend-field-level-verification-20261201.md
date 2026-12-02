# 前端逐字段核验报告 —— SPAPI 落地数据到前端主页组织端的完整拉回验证（2026-12-01）

## 一、任务与结论

按用户要求，不再纠结下载链路，直接到**前端主页组织端**（商品列表页 `/amazon/sale/listing`，组织 Aecob）对**每一个字段、每一个值**做字段级核验，确认 SPAPI 落地的数据都被正确拉回并正确显示。

> **结论：拉回链路正确，12 个业务字段逐字段核对无误；294 个有访问量的 SKU 实现 DB 汇总表 = API = 前端 DOM 三层完全一致（294/294，0 差异）。**
> 前端大量 `-|0%` 不是拉取/显示错误，而是**这些 SKU 在 SPAPI 流量报表窗口内本身没有流量明细**（原始报表明细仅 205 行 / 126 个 SKU），属源数据覆盖范围问题。

## 二、核验范围与方法

| 维度 | 内容 |
| --- | --- |
| 前端页面 | 商品列表页（主页组织端）`/amazon/sale/listing`，组织=Aecob，站点=美国 |
| 数据来源 API | `/amazon/api/v1/report/product/productInfo/productList` |
| 覆盖量 | **全量 673 个 SKU**（7 页 × 每页 100 条翻页抓取，DOM 673 行 / 673 唯一 SKU / API 673 条，按 SKU 100% 对齐） |
| 核对方法 | 每页浏览器真实渲染后，解析 DOM 单元格文本 → 与同一响应 API 返回值逐字段比对 |
| 三层核验 | 对有访问量的 SKU，追加查生产库汇总表 `t_product_in_ses`，验证 DB = API = DOM |

## 三、逐字段核对结果（DOM 显示值 vs API 返回值）

| 字段 | 后端 API 字段 | 来源表/链路 | 核对结果 |
| --- | --- | --- | --- |
| SKU | `sku` | `t_product_info` | ✅ 673/673 |
| ASIN | `asin` | `t_product_info` | ✅ 673/673 |
| 售价 | `changeprice` | `t_product_info` | ✅ 673/673 |
| 日均销量 | `averageSalesDay` | 销售汇总 | ✅ 673/673 |
| 销量排名 | `rank` | 销售汇总 | ✅ 673/673 |
| 7天销量 | `sumweek` | 销售汇总 | ✅ 673/673 |
| 30日销量\|退货 | `sales15`/`ordermonth` | 销售汇总 | ✅ 673/673 |
| **7日访问量** | `sessions` | **`t_product_in_ses.session_day7` ← pageviews ← SPAPI** | ✅ 671/673（另 2 条 API=0→DOM 显示`-`，语义等价） |
| **转化率** | `sessionrate` | **`t_product_in_ses.session_rate7` ← units/rows** | ✅ 673/673 |
| 购物车比例 | `buybox` | 广告/流量汇总 | ✅ 672/673（1 条 97.725→显示 97.73%，前端保留 2 位小数） |
| 可售库存 | `afnFulfillableQuantity` | FBA 库存报表 | ✅ 全部符合前端空值规则 |
| 可售天数 | `dayfulfilla` | 库存/销量推算 | ✅ 全部符合前端封顶规则 |

**所谓"不匹配"逐条溯源，全部是前端格式化约定，无一是数据错误**（均已在前端源码 `wimoor-ui/src/.../products/components/table.vue` 与 `utils/index.js`、`utils/null-transform.js` 中确认）：

- `NullTransform`：null/undefined/空串 → 显示 `-`（如 `buybox=null` → `-%`、`sessions=0` 相关显示）
- `formatFloat(src,2)`：四舍五入保留 2 位（如 `97.725` → `97.73`）
- `formatPercent(src)`：×100 后保留 2 位（如 `0.26` → `26`）
- `dayfulfilla > 180`：前端封顶显示"大于180"（如 API `120000/10000/220000` 等大值）
- 可售库存：API `null` 与 `0` 前端分别映射为 `0`/`-`

## 四、三层一致性核验（DB = API = DOM）

对全部 **294 个有访问量的 SKU**，按 SKU 精确比对生产库 `t_product_in_ses.session_day7/session_rate7` 与 API 返回值：

| 指标 | 结果 |
| --- | --- |
| 期望有值 SKU | 294 |
| DB 查到有值 | 294 |
| 三层匹配 | **294 / 294** |
| DB 无记录 | 0 |
| 三层不一致 | **0** |

样本（端到端逐层一致）：

| SKU | ASIN | DB session_day7 / rate7 | API sessions / rate | 前端 DOM |
| --- | --- | --- | --- | --- |
| 08-UIWH-TGL0 | B0DW91WVR2 | 300 / 0.2600（u7=78） | 300 / 0.26 | **300 \| 26%** |
| 03-D3IL-3T0P | B0B18QTVRY | 4 / 0.2500（u7=1） | 4 / 0.25 | **4 \| 25%** |
| 0M-WH51-2QYA | B0DX1VX1ZR | 14 / 0.1429（u7=2） | 14 / 0.1429 | **14 \| 14.29%** |

## 五、链路代码核验（确认字段确由 SPAPI 落地数据驱动）

| 环节 | 代码/表 | 说明 |
| --- | --- | --- |
| SPAPI 报表下载 | `ReportAmzSalesAndTrafficBusinessServiceImpl` | `GET_SALES_AND_TRAFFIC_REPORT` 落 `t_amz_product_pageviews(_download)`，SKU 列统一写 ASIN（childAsin>parentAsin） |
| 窗口内原始明细 | `t_amz_product_pageviews` | 窗口 `curdate()-9 ~ curdate()-2`：**205 行 / 126 SKU / 11-22~11-29 / sessions 合计 9036 / units 合计 1223** |
| 汇总 | `ProductInOptMapper.xml` `updateBySessionRpt` | `session_day7=v.Sessions`、`session_rate7=unitsOrdered/Sessions`、join `v.sku=i.asin` |
| 汇总表 | `t_product_in_ses` | `session_day7 / session_rate7 / units_ordered7` |
| API 组装 | `ProductInfoMapper.xml:286` | `ses.session_day7 sessions, ses.session_rate7 sessionrate, ses.units_ordered7 unitsordered7` + `left join t_product_in_ses ses on t.id=ses.pid` |
| 前端渲染 | `table.vue:259` | `{{NullTransform(sessions)}} \| {{formatPercent(sessionrate)}}%` |

链路每一环均已核对，字段语义与 join 口径一致，无断点。

## 六、`-|0%` 行的真实原因（非 bug）

- 全量 673 SKU 中，294 个有 7 日访问量，**379 个显示 `-|0%`**。
- 这 379 个 SKU 在 SPAPI 流量报表窗口内的原始明细里**没有对应的 ASIN 行**（原始报表窗口仅 126 个 SKU 有流量数据）。
- 因此汇总表 `session_day7` 为 NULL，前端按规则显示 `-|0%`。
- 这不是拉取错误，也不是显示错误，而是**亚马逊 SPAPI 报表本身未返回这些 ASIN 的 Sessions 数据**（可能因无流量、未投保、报表口径或历史补数未覆盖这些天）。

## 七、交付物

- 逐字段核对全量明细：`outputs/field-audit-rows.json`（673 行 DOM/API 对照）
- 逐字段汇总：`outputs/field-audit-v4.json`
- 三层核验结果：`outputs/db-three-layer-verify.json`
- 前端组织端截图：`outputs/org-confirm-top.png`（页面顶部筛选+表头）、`outputs/org-confirm-datarow.png`（有值行渲染）
- 核验脚本：`scripts/field-audit-v4.mjs`、`scripts/db-three-layer-verify.py`、`scripts/shot-org-confirm.mjs`
