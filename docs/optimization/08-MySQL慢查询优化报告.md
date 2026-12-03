# 08 — MySQL 慢查询优化报告

> 性质：只读分析 + 优化方案（**未在生产执行 DDL/改数据**）。事实来源：2026-12-03 生产采集。

---

## 1. MySQL 现状

| 项 | 值 |
|---|---|
| 版本 | MySQL 8.0.46（容器 wm-p0-mysql，宿主端口 13306） |
| 慢查询日志 | **OFF**（未开启） |
| long_query_time | 10 秒（即便开启也过高） |
| max_connections | 300 |
| Threads_connected | 37 |
| innodb_buffer_pool_size | 512MB（536870912） |
| mysql.slow_log | 存在，0 行（因慢查询未开启） |

### 数据库清单（11 个业务库）
db_admin / db_ai / db_amazon / db_amazon_adv / db_datamove / db_erp / db_finance / db_quartz / db_quote + 系统库。

---

## 2. 核心判断

**当前无法从生产获取真实慢 SQL 清单**——因为 `slow_query_log=OFF`，`mysql.slow_log` 为空。要分析慢 SQL，必须先开启慢查询日志并采集一段时间（任务书要求只读，本轮不开启，仅出方案）。

不能盲目加索引——必须分析执行计划（EXPLAIN）、数据量、索引选择性。

---

## 3. 慢查询监控方案（待审批）

### 开启慢查询（需在维护窗口，人工审批）
```sql
SET GLOBAL slow_query_log = 'ON';
SET GLOBAL long_query_time = 1;   -- 从 10s 降到 1s
SET GLOBAL log_queries_not_using_indexes = 'ON';  -- 记录未用索引的查询（谨慎，量大）
SET GLOBAL slow_query_log_file = '/var/lib/mysql/slow.log';
```
或写入 `my.cnf` 持久化。

### 采集与分析
- 运行 24–72 小时后，用 `mysqldumpslow` / `pt-query-digest` 汇总 Top N 慢 SQL。
- 重点覆盖：Amazon 订单/商品/库存/广告同步相关 SQL（数据量大、查询频繁）。

---

## 4. 已知关注点（基于业务特性）

| 关注点 | 理由 |
|---|---|
| 商品/订单大表分页 | 深度分页 OFFSET 大，需覆盖索引优化 |
| 库存/销量聚合查询 | 可能全表扫描，需检查 GROUP BY 索引 |
| 同步任务批量写入 | 大事务、唯一键冲突，需检查索引与 batch 大小 |
| 重复查询 | 同一请求多次相同 SQL，考虑缓存（已有 Redis） |
| 连接池 | Druid 配置需核对 maxActive，避免 300 连接打满 |

---

## 5. 优化建议（原则）

1. **先监控后优化**：开启慢日志 → 采集 → EXPLAIN 分析 → 针对性加索引。
2. **索引顺序**：WHERE 高选择性列优先，联合索引遵循最左前缀。
3. **避免**：盲目加单列索引、在索引列上做函数运算、SELECT *。
4. **验证**：每项优化前后对比 EXPLAIN 的 type/rows/Extra。
5. **回滚**：索引变更记录 DDL，可 DROP 回滚。

---

## 6. 连接池与 Buffer Pool

- innodb_buffer_pool_size=512M 对 7.5G 内存、11 个库的场景偏小，但考虑到系统内存已紧张（见 05），**不建议此时加大**（会加剧 Swap）。
- 待内存优化（Nacos/amazon-adv 释放 ~900M）后，可评估提升至 1G。

---

## 7. 验证方法
- `EXPLAIN` 对比优化前后。
- `SHOW PROFILE`（MySQL 8 需开启）。
- `performance_schema.events_statements_summary_by_digest` 查看 SQL  digest 统计。

---

## 8. 执行约束
- **不允许直接在生产数据库执行 DDL 或修改数据**——所有索引变更需审批 + 备份 + 低峰执行。
- 所有分析只读。

**当前状态：监控方案完成（C），慢查询未开启，无真实慢 SQL 清单（E：缺生产运行时数据）。**
