-- ============================================================
-- 12-cleanup-null-marketplace.sql
-- 目的：清理 t_product_info 中 marketplaceid=NULL 的历史残缺副本
-- 背景：诊断发现 175 条 marketplaceid=NULL 的商品，163 条 name 与 US 商品
--       完全重合（唯一 name 数=131，与 US 一致），createdate 全为 NULL，
--       系早期 US 数据的残缺副本，非 CA/MX 有效数据。
--       这些记录 marketplaceid 为空，前端按站点过滤时不会展示，属隐形脏数据。
--       唯一键 (amazonAuthId,marketplaceid,sku) 中 MySQL 的 NULL 互不相等，
--       故它们既不与正常记录冲突，也无业务价值。
-- 安全策略：先整行备份到独立表（可随时恢复），再按精确条件删除，最后校验。
-- 幂等：备份表用 IF NOT EXISTS；DELETE 重复执行删 0 行；可安全重跑。
-- 回滚：INSERT INTO t_product_info SELECT * FROM t_product_info_null_backup_20261201;
-- ============================================================

USE db_amazon;

-- 1) 整行备份（仅首次建立，保留删除前的原始记录）
CREATE TABLE IF NOT EXISTS t_product_info_null_backup_20261201 AS
SELECT * FROM t_product_info WHERE marketplaceid IS NULL;

-- 2) 精确删除：仅 marketplaceid 为空的残缺副本
DELETE FROM t_product_info WHERE marketplaceid IS NULL;

-- 3) 校验：源表应无 NULL 残留，备份表保留原始条数
SELECT COUNT(*) AS remaining_null_marketplace FROM t_product_info WHERE marketplaceid IS NULL;
SELECT COUNT(*) AS backed_up_rows FROM t_product_info_null_backup_20261201;
