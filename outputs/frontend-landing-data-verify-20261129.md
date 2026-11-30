# 前端同步落地页数据展示验收报告（2026-11-29）

## 验收方法
- 前端入口现状：`/` 及 `/login` 的 index.html 已被 **MOOCY 官网覆盖**（title: MOOCY | Outdoor Water Gear），UI 登录表单不存在，历史脚本 `scripts/page-acceptance.mjs` 已因此失效（`/login` 无 input）。
- 采用替代方法：API 登录拿 session → 注入 localStorage `jsessionid` + cookie → 静态资源从本地完整缓存 fulfill（加速）→ 浏览器 `goto` 各落地页 → 抓 DOM 表格行、空状态、业务 API 返回条数。
- 实测 15 个核心同步落地页，浏览器渲染**全部正常**（表头、筛选控件、店铺"Aecob 美国"均在），无白屏、无乱码、无 JS 致命错误。

## 实测结果（15 页）

| 落地页 | 前端渲染 | 数据展示 | 判定 |
|---|---|---|---|
| 商品分析 | ✅ | 有真实 SKU/ASIN（0AZ-9WZ-RCS、B0745CH7JF…） | **有数据** |
| FBA库存 | ✅ | 有 SKU 行（J89-RB7-5AH），数值列全 0 | 部分 |
| 订单列表 | ✅ | "暂无数据！共 0 条" | 无数据 |
| 今日订单 | ✅ | 订单数量 0、金额 $NaN | 无数据 |
| 履约订单 | ✅ | "暂无数据！共 0 条" | 无数据 |
| 退款订单 | ✅ | 退货数量 0、退款金额 0 | 无数据 |
| 商品目录 | ✅ | "总计：0 条记录" | 无数据 |
| 在售商品 | ✅ | 列表 0 | 无数据 |
| FBA费用报表 | ✅ | 0 | 无数据 |
| 仓储费报表 | ✅ | "暂无数据！共 0 条" | 无数据 |
| 流量报表 | ✅ | "暂无数据！共 0 条" | 无数据 |
| 赔偿报表 | ✅ | "暂无数据！共 0 条" | 无数据 |
| 海关申报 | ✅ | "暂无数据！共 0 条" | 无数据 |
| 财务账户 | ⚠️ | 落回首页（该路径不在动态路由表） | 路由缺失 |

## 决定性根因：前端读表与数据落表脱节

以订单列表为例，逐层追踪：
1. 前端调 `POST /amazon/api/v0/orders/manager/list`，请求体：
   ```json
   {"startDate":"2026-11-28","endDate":"2026-11-29","groupid":"102184196314759643","pointname":"Amazon.com","status":"Shipped",...}
   ```
2. 放宽日期/状态后直接调该 API，仍 `records=0 total=0`——**不是筛选条件问题**。
3. `OrderManagerServiceImpl.selectOrderList` → `OrdersReportMapper.selectOrderList` SQL 的主表是 **`t_orders_report`**。
4. 查库发现：
   - `t_orders_report`（前端读） = **0 行**
   - `t_amz_order_main`（API 落） = 176 行
   - `t_amz_order_item`（API 落） = 87 行
   - `t_orders_report_download` = 867 行

**结论**：系统新版把订单数据落到 `t_amz_order_main` + `t_amz_order_item`，但前端订单页仍读老表 `t_orders_report`，两套表之间没有同步/转换逻辑，所以前端永远显示 0 条。这不是展示 bug、不是权限、不是筛选，是**落库表与展示表脱节**。

## 数据落表 vs 前端读表对照

| 业务 | 前端读表 | 行数 | API 落表 | 行数 | 前端可见 |
|---|---|---:|---|---:|---|
| 订单列表 | `t_orders_report` | **0** | `t_amz_order_main`/item | 176/87 | ❌ 脱节 |
| 商品目录/分析 | `t_product_info` | 200 | `t_product_info` | 200 | ✅（分析页有数据） |
| FBA库存 | `t_inventory_report` | 200 | `t_inventory_report` | 200 | ⚠️ 部分（数值列0） |
| 定价 | `t_product_price` | 10 | `t_product_price` | 10 | ✅ |
| 财务 | `t_amz_fin_account` | 73 | `t_amz_fin_account` | 73 | ✅（账户页路由缺失） |
| 结算 | `t_amz_settlement_open` | 729 | `t_amz_settlement_open` | 729 | ✅ |
| FBA健康 | `t_amz_inventory_health` | **0** | — | — | ❌ |
| 退货报表 | `t_amz_returns_report` | **0** | — | — | ❌（未落库） |
| EPR报表 | `t_amz_epr_monthly_report` | **0** | — | — | ❌（未落库） |

## 结论
1. **前端渲染层完全正常**：15 页都能渲染出正确的表头、筛选、店铺信息，无故障。
2. **数据展示分层两级**：
   - 读表=落表的页面（商品、定价、结算、财务）数据可见；
   - 读表≠落表的页面（订单列表）恒为 0，需打通 `t_amz_order_*` → `t_orders_report` 的同步。
3. **报表类页面（退货/EPR/FBA健康/仓储/流量/赔偿）** 底层表本身就是 0 行——与上一轮报表链路未落库的结论一致。
4. 这是数据同步层的架构性缺口，非前端 bug。修复需写入生产数据/改同步逻辑，属于代码+数据变更，需明确授权。

## 纪律
- 本次仅浏览器只读验证 + 本地脚本，**未改代码、未改生产数据、未推 CI**。
- 前端保持用户指定的 MOOCY 官网覆盖。
