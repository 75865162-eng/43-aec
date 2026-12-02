-- ============================================================
-- 13-fix-adv-auth-token-length.sql
-- 目的：扩容 t_amz_adv_auth.access_token / refresh_token 字段
-- 背景：2026-12-01 生产配置真实广告凭证时，saveByRefreshToken 换取到的
--       access_token 实际长度 869（JWT + Bearer 前缀 876），超过原字段
--       varchar(800)，导致 updateAll 抛 DataTruncation，access_token 写不进去，
--       后续 captureProfiles 未执行、profile 表 0 行、广告管理无数据。
--       refresh token 当前 673 字符且会 rotation，一并扩容留足余量。
-- 说明：Amazon 广告 API 的 access_token 为 JWT，长度随时可能超过 800，
--       4096 为安全余量。仅改字段长度，不改数据语义。
-- 幂等：ALTER TABLE MODIFY 重复执行无副作用；可安全重跑。
-- 回滚：ALTER TABLE t_amz_adv_auth MODIFY COLUMN access_token varchar(800),
--       MODIFY COLUMN refresh_token varchar(800);（仅当确认无超长 token 时）
-- ============================================================

USE db_amazon_adv;

ALTER TABLE t_amz_adv_auth
  MODIFY COLUMN access_token varchar(4096) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL,
  MODIFY COLUMN refresh_token varchar(4096) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL;

-- 校验
SHOW COLUMNS FROM t_amz_adv_auth LIKE 'access_token';
SHOW COLUMNS FROM t_amz_adv_auth LIKE 'refresh_token';
