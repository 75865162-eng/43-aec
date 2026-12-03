-- ============================================================
-- 02 字符集迁移模板（幂等 + 备份 + 校验 + 回滚）
-- ⚠️ 这是模板，不是可直接执行脚本。必须先执行 01_precheck_readonly.sql
--    并确认 E 段无超长索引风险，再按表实例化。
-- 替换占位符：<DB> <TABLE> <OLD_COLLATION> <NEW_COLLATION>
-- ============================================================

-- ---------- 步骤 0：前置备份（必须！）----------
-- 在维护窗口用 mysqldump 备份目标表，示例（在 shell 执行，非 SQL）：
--   mysqldump -h<HOST> -P<PORT> -u<USER> -p<PASS> \
--     --single-transaction --routines --triggers \
--     <DB> <TABLE> > backup_<DB>_<TABLE>_$(date +%Y%m%d_%H%M).sql
-- 备份文件须校验非空且可 grep 到 CREATE TABLE。

-- ---------- 步骤 1：幂等判断（迁移前确认当前字符集）----------
SELECT TABLE_COLLATION
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = '<DB>' AND TABLE_NAME = '<TABLE>';
-- 若已是 utf8mb4 目标字符集，跳过后续步骤。

-- ---------- 步骤 2：数据校验（重复/空值/超长）----------
-- 执行 01_precheck_readonly.sql 的 D/E 段，确认该表无索引超长风险。
-- 若有 varchar(255) 且带索引的列，utf8mb4 下 255*4=1020 > 767，
-- 需先评估是否缩短索引前缀，不能直接转换。

-- ---------- 步骤 3：执行迁移（ALTER TABLE，幂等通过前置判断实现）----------
-- 注意：ALTER TABLE 本身无 IF NOT EXISTS，幂等靠步骤1判断 + 人工确认。
-- ALTER TABLE `<DB>`.`<TABLE>`
--   CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;

-- ---------- 步骤 4：迁移后校验 ----------
-- SELECT TABLE_COLLATION FROM information_schema.TABLES
--   WHERE TABLE_SCHEMA='<DB>' AND TABLE_NAME='<TABLE>';
-- 抽样校验中文数据未乱码：
-- SELECT <文本列> FROM `<DB>`.`<TABLE>` LIMIT 5;

-- ---------- 步骤 5：回滚（见 04_rollback_template.sql）----------
-- 一旦校验失败，立即按备份文件恢复，不要在原表上二次 ALTER。

-- ============================================================
-- 幂等性说明：
--   本框架不依赖 ALTER 的 IF NOT EXISTS（MySQL 不支持），
--   而是靠「步骤1查当前字符集 → 已是目标则跳过」实现幂等。
--   重复执行本框架不会造成数据损坏。
-- ============================================================
