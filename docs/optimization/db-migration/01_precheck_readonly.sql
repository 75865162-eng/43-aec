-- ============================================================
-- 01 只读校验脚本（可在维护窗口执行，零写入）
-- 用途：为后续字符集迁移 / 加主键提供真实数据依据
-- 执行方式：逐库 USE 后执行；把 <TABLE> 替换为实际表名
-- 原则：本脚本只 SELECT，不 ALTER / UPDATE / DELETE / INSERT
-- ============================================================

-- ---------- A. 表数据量与基本信息 ----------
SELECT
    TABLE_SCHEMA, TABLE_NAME, TABLE_ROWS, ENGINE,
    TABLE_COLLATION, ROW_FORMAT, CREATE_TIME, UPDATE_TIME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA IN ('db_admin','db_amazon','db_amazon_adv','db_erp','db_finance','db_quote','db_ai')
  AND (
    TABLE_COLLATION LIKE 'latin1%'
    OR TABLE_COLLATION LIKE 'utf8mb3%'
    OR TABLE_NAME IN (
      't_sys_tool_notepad','t_sys_user_group','t_product_usercategory',
      't_erp_inventory_status','t_purchase_quote_form'
    )
  )
ORDER BY TABLE_SCHEMA, TABLE_NAME;

-- ---------- B. 字符集不一致列明细 ----------
SELECT
    TABLE_SCHEMA, TABLE_NAME, COLUMN_NAME, CHARACTER_SET_NAME, COLLATION_NAME, COLUMN_TYPE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA IN ('db_admin','db_amazon','db_amazon_adv','db_erp','db_finance','db_quote','db_ai')
  AND CHARACTER_SET_NAME IN ('latin1','utf8mb3')
ORDER BY TABLE_SCHEMA, TABLE_NAME, ORDINAL_POSITION;

-- ---------- C. 无主键表清单（生产实测，替代静态推断） ----------
SELECT t.TABLE_SCHEMA, t.TABLE_NAME, t.TABLE_ROWS, t.TABLE_COLLATION
FROM information_schema.TABLES t
LEFT JOIN information_schema.TABLE_CONSTRAINTS c
  ON c.TABLE_SCHEMA = t.TABLE_SCHEMA
 AND c.TABLE_NAME = t.TABLE_NAME
 AND c.CONSTRAINT_TYPE = 'PRIMARY KEY'
WHERE t.TABLE_SCHEMA IN ('db_admin','db_amazon','db_amazon_adv','db_erp','db_finance','db_quote','db_ai')
  AND t.TABLE_TYPE = 'BASE TABLE'
  AND c.CONSTRAINT_NAME IS NULL
ORDER BY t.TABLE_ROWS DESC;

-- ---------- D. 加主键前唯一性校验模板（关键！）----------
-- 对每张候选表，把 <TABLE> 和 <PK_COL> 替换为实际值，逐条执行。
-- 只有「重复行数 = 0」且「空值行数 = 0」才允许执行加主键 DDL。
--
-- SELECT '<TABLE>.<PK_COL> 重复行数', COUNT(*) FROM (
--   SELECT <PK_COL>, COUNT(*) c FROM <TABLE>
--   GROUP BY <PK_COL> HAVING c > 1
-- ) x;
--
-- SELECT '<TABLE>.<PK_COL> 空值行数', COUNT(*) FROM <TABLE> WHERE <PK_COL> IS NULL;
--
-- SELECT '<TABLE> 总行数', COUNT(*) FROM <TABLE>;

-- ---------- E. 字符集转换前长度风险校验 ----------
-- utf8mb3/latin1 -> utf8mb4 后，索引列可能超长（utf8mb4 每字符最多 4 字节）。
-- 检查带索引的 varchar/char 列在 utf8mb4 下的最大可能字节数。
SELECT
    TABLE_SCHEMA, TABLE_NAME, COLUMN_NAME, COLUMN_TYPE,
    CHARACTER_MAXIMUM_LENGTH,
    CHARACTER_MAXIMUM_LENGTH * 4 AS max_bytes_utf8mb4
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA IN ('db_admin','db_amazon','db_amazon_adv','db_erp','db_finance','db_quote','db_ai')
  AND CHARACTER_SET_NAME IN ('latin1','utf8mb3')
  AND DATA_TYPE IN ('varchar','char')
  AND CHARACTER_MAXIMUM_LENGTH * 4 > 767   -- InnoDB 单列索引前缀上限参考值
ORDER BY max_bytes_utf8mb4 DESC;
