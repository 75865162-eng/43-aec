-- AI 模型配置菜单（条条 ERP 迁移补齐）。独立迁移文件，避免改动已有脚本的 checksum。
-- 全部使用 db_admin. 全限定名：migrate.sh 会对 db_admin 与 db_ai 都执行本目录脚本，
-- 全限定确保在对 db_ai 执行时也只操作 db_admin 且幂等成功。
SET NAMES utf8mb4;

INSERT IGNORE INTO db_admin.t_sys_menu
  (`id`,`name`,`parent_id`,`path`,`component`,`icon`,`sort`,`visible`,`gmt_create`,`gmt_modified`)
VALUES
  (1012210,'AI模型配置',1012171,'/sys/ai/settings','sys/ai/settings/index','Setting',16,1,NOW(),NOW());

-- 超级管理员角色授权（wimoor.admin-scope=all 亦可见全部，这里显式授权保证普通管理员可见）
INSERT IGNORE INTO db_admin.t_sys_role_menu (`role_id`,`menu_id`) VALUES (26138972975989600, 1012210);
