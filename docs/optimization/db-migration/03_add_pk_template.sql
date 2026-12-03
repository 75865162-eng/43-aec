-- ============================================================
-- 03 加主键模板（先校验唯一性，再执行）
-- ⚠️ 这是模板，不是可直接执行脚本。必须先执行 01_precheck_readonly.sql
--    的 D 段，确认重复行数=0 且空值行数=0。
-- 替换占位符：<DB> <TABLE> <PK_COL> <PK_TYPE>
-- ============================================================

-- ---------- 步骤 0：前置备份（必须！）----------
--   mysqldump -h<HOST> -P<PORT> -u<USER> -p<PASS> --single-transaction \
--     <DB> <TABLE> > backup_<DB>_<TABLE>_$(date +%Y%m%d_%H%M).sql

-- ---------- 步骤 1：唯一性 + 空值校验（硬性前置）----------
-- 重复行数必须为 0：
-- SELECT COUNT(*) AS dup_rows FROM (
--   SELECT <PK_COL> FROM `<DB>`.`<TABLE>`
--   GROUP BY <PK_COL> HAVING COUNT(*) > 1
-- ) d;
-- 空值行数必须为 0：
-- SELECT COUNT(*) AS null_rows FROM `<DB>`.`<TABLE>` WHERE <PK_COL> IS NULL;
-- 总行数（用于加主键后比对，必须一致）：
-- SELECT COUNT(*) AS total_rows FROM `<DB>`.`<TABLE>`;

-- ⚠️ 若 dup_rows > 0 或 null_rows > 0，禁止加主键！
--   这说明该列不能作为主键，需另选列或先做数据清洗（清洗须业务确认）。

-- ---------- 步骤 2：检查是否已有主键（幂等判断）----------
-- SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
-- WHERE TABLE_SCHEMA='<DB>' AND TABLE_NAME='<TABLE>'
--   AND CONSTRAINT_TYPE='PRIMARY KEY';
-- 返回 >0 则跳过后续步骤。

-- ---------- 步骤 3：执行加主键 ----------
-- ALTER TABLE `<DB>`.`<TABLE>`
--   ADD PRIMARY KEY (`<PK_COL>`);
-- 若列非 NOT NULL，需先 MODIFY：
-- ALTER TABLE `<DB>`.`<TABLE>`
--   MODIFY COLUMN `<PK_COL>` <PK_TYPE> NOT NULL,
--   ADD PRIMARY KEY (`<PK_COL>`);

-- ---------- 步骤 4：加主键后校验 ----------
-- 行数必须与步骤1的 total_rows 一致：
-- SELECT COUNT(*) AS after_rows FROM `<DB>`.`<TABLE>`;
-- 确认主键已生效：
-- SHOW INDEX FROM `<DB>`.`<TABLE>` WHERE Key_name='PRIMARY';

-- ---------- 步骤 5：回滚 ----------
-- 见 04_rollback_template.sql。

-- ============================================================
-- 为何不直接输出 21 张表的加主键 DDL？
--   静态建表脚本中这些表大多没有明确的唯一 NOT NULL 列
--   （如 userid+groupid 关联表、char(36) 可空 id），
--   盲目加主键会因重复值/空值失败，甚至选错列导致数据语义错误。
--   必须先在维护窗口用真实数据执行步骤1校验，通过后才能实例化。
-- ============================================================
