# 前端 SKU 库存与 ASIN 匹配核对报告（2026-12-01）

## 一、核对目标
到前端确认每个 SKU 的库存数量显示正确、SKU 与 ASIN 能匹配。

## 二、核对方法（端到端，生产真实数据）
1. 登录生产前端 `http://43.143.28.153:8080`（账号 1/1，MOOCY 登录页 → Internal Login）。
2. 进入商品分析页 `/amazon/sale/listing`，该页商品表格调用 `POST /amazon/api/v1/report/product/productInfo/productList`，一次拉全美国站 674 条商品。
3. 从数据库 `db_amazon.t_inventory_report`（美国站 578 行，isnewest=1）导出库存真值（sku/asm/afn_fulfillable_quantity）。
4. 以 SKU 为主键逐条比对：**前端 SKU ↔ 数据库 SKU、前端 ASIN ↔ 数据库 ASIN、前端可售库存 ↔ 数据库 afn_fulfillable_quantity**。
5. 再对前端页面 DOM 实测"可售库存"文本，并单独触发 FBA 弹窗 `findFBA` 核对明细。

## 三、核对结果 ✅

| 项目 | 数量 | 结果 |
| --- | --- | --- |
| 前端商品总数（美国站） | 674 | — |
| 数据库有库存记录的 SKU | 578 | 全部逐条比对 |
| **SKU 匹配且 ASIN 一致且库存一致** | **578** | **0 处不匹配** |
| 库存不一致 | 0 | ✅ |
| ASIN 不一致 | 0 | ✅ |
| 前端可售 NULL / 数据库无库存记录 | 96 | 正常（无 FBA 库存的商品） |

**结论：所有有库存记录的 SKU，库存数量与 ASIN 均 100% 正确匹配。**

### 前端页面 DOM 实测（可售库存文本）
| SKU | ASIN | 页面显示 | 数据库值 | 一致 |
| --- | --- | --- | --- | --- |
| 02E-DC0-UD1 | B07BXRYQHV | 21 | 21 | ✅ |
| 03-D3IL-3T0P | B0B18QTVRY | 12 | 12 | ✅ |
| 08-UIWH-TGL0 | B0DW91WVR2 | 44 | 44 | ✅ |
| 0M-WH51-2QYA | B0DX1VX1ZR | 31 | 31 | ✅ |
| 16-WLBG-B8HK | B0B18RNXDF | 34 | 34 | ✅ |
| 17-6AZ0-61W1 | B0C89WL324 | 1 | 1 | ✅ |
| 1BC-890-CKH | B07799SC9C | 9 | 9 | ✅ |

### FBA 库存弹窗实测（本次修复目标 SKU）
调用 `/amazon/api/v0/inventry/findFBA?...&sku=V3-PLG8-83A2`：
- 仓库：**FBA-美国**
- 可售：**759**、预留：**145**、总库存：**1105**、入库中 200、待收货 1
- 与数据库 `t_inventory_report` 记录（可售 759 / 预留 145 / 总 1105）完全一致 ✅

## 四、备注
- 96 个前端显示可售 "-"/NULL 的 SKU，在库存表中无对应记录，属于"无 FBA 库存"的正常状态，非显示错误。
- SKU↔ASIN 映射在前端列表、页面 DOM、弹窗三个层面均与数据库一致，无错位。
- 逐条明细见 `sku-inventory-ui-verification-20261201.json`（674 行）。
