# AEC ERP 数据库索引健康度分析与幂等迁移脚本框架

> 生成时间：2026-12-03　｜　数据来源：`aec/init-config/mysql/数据库结构`（HeidiSQL 从 MySQL 8.0.36 导出的建表脚本）
> 本目录为**云电脑侧静态分析产物**，不连接、不修改任何生产数据库。

## 一、范围与红线

- 分析对象：790 个建表脚本，覆盖 10 个库（admin/ai/amazon/amazon_adv/datamove/erp/finance/quartz/quote/seata）。
- 用户决策：优化结构 + 全量迁移保留数据（不空库重建、不丢数据）。
- **前置红线**：
  1. 生产 `slow_query_log` 未确认，真实慢 SQL 清单须在维护窗口只读采集后补充；
  2. 本报告仅基于建表脚本的**静态结构**，不含生产真实数据量、基数、重复值分布；
  3. 任何 `ALTER TABLE` 前必须在维护窗口用真实数据执行校验 SQL，校验通过才可上线；
  4. 所有脚本幂等、可回滚、含前置备份步骤；禁止直接对生产执行。

## 二、静态分析结论

### 2.1 引擎与字符集

| 项 | 实测 | 评价 |
|---|---|---|
| 存储引擎 | InnoDB 790/790 | ✅ 统一，无需处理 |
| 字符集 utf8mb4 | 749 | ✅ 主流 |
| 字符集 utf8mb3 | 34 | ⚠️ 不支持 4 字节字符（emoji 等），建议评估后迁移 |
| 字符集 latin1 | 6 | ⚠️ 中文存储有乱码风险，优先级高 |
| 未指定字符集 | 1 | ⚠️ 依赖库默认，建议显式声明 |

### 2.2 无主键表（21 张）

InnoDB 无显式主键会使用隐藏聚簇索引，影响复制性能与数据定位。但**加主键须先确认唯一性**，绝大多数候选表缺少明确唯一列，故本轮只输出校验脚本，不输出直接加主键的 DDL。

清单见第三节。

## 三、待处理清单（均需真实数据校验后执行）

### 3.1 latin1 表（优先级高）

```
db_admin/t_sys_tariff_packages_append_discount.sql
db_admin/t_sys_tariff_packages_append.sql
db_admin/t_sys_video.sql
db_amazon/t_orders_reviews_customer.sql
db_amazon/t_product_in_review_order.sql
db_amazon/t_product_price_locked.sql
```

### 3.2 utf8mb3 表（34 张，节选）

```
db_admin/t_role_adv_group.sql, t_role_group.sql, t_sys_dept.sql,
t_sys_quartz_task.sql, t_sys_customer_invoice.sql, undo_log.sql, ...
db_amazon/t_productformat.sql, t_producttier.sql, t_pro_rcd_dimensions.sql, ...
db_erp/t_erp_material_consumable_safety_stock.sql, ...
```

### 3.3 无主键表（21 张）

```
db_admin:  t_sys_customer_order_refund, t_sys_tariff_packages_append_discount,
           t_sys_tool_notepad, t_sys_user_group, t_user_oldpassword
db_amazon: t_amazon_group_custom, t_amz_returns_status,
           t_amz_ship_fulfillment_anysis_center, t_fba_fbasipp, t_product_usercategory
db_erp:    t_erp_inventory_record_form, t_erp_inventory_status,
           t_erp_order_ship_plan_form, t_erp_purchase_alibaba_order_receiverinfo,
           t_erp_purchase_alibaba_order_tradeterms, t_erp_purchase_form_entry_history,
           t_erp_turnover_rate, t_erp_unsalable
db_quote:  t_purchase_alibaba_order, t_purchase_alibaba_order_item, t_purchase_quote_form
```

## 四、脚本框架说明

| 文件 | 用途 | 是否可直接执行 |
|---|---|---|
| `01_precheck_readonly.sql` | 只读校验：数据量、重复值、空值、字符集现状 | ✅ 只读，可在维护窗口执行 |
| `02_charset_migration_template.sql` | 字符集迁移模板（幂等+备份+校验+回滚） | ❌ 模板，需按表填入实际值 |
| `03_add_pk_template.sql` | 加主键模板（先校验唯一性，再执行） | ❌ 模板，需按表填入实际值 |
| `04_rollback_template.sql` | 回滚模板 | ❌ 模板 |

**使用流程**：维护窗口 → 执行 01 只读校验 → 校验通过 → 按表实例化 02/03 → 备份 → 执行 → 异常时执行 04 回滚。

## 五、明确不做的事

- 不生成 802 张表的"全量迁移脚本"——无真实数据/无测试库，盲写违反"以实际数据为准"原则；
- 不猜测任何唯一键、索引列、字段类型修改——所有需数据支撑的项均标"待维护窗口确认"；
- 不碰生产数据库（本轮零写入）。
