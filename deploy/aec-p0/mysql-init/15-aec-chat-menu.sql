-- AEC AI 问答菜单：新增入口指向 /sys/ai/chat（走编排器 + ToGo API 的真实问答页）。
-- 独立于已有菜单脚本，避免改动其 checksum；全限定 db_admin.，对 db_ai 执行时也幂等成功。
SET NAMES utf8mb4;

INSERT IGNORE INTO db_admin.t_sys_menu
  (`id`,`name`,`parent_id`,`path`,`component`,`icon`,`sort`,`visible`,`gmt_create`,`gmt_modified`)
VALUES
  (1012212,'AEC AI问答',1012171,'/sys/ai/chat','sys/ai/chat/index','ChatDotRound',18,1,NOW(),NOW());

-- 授权给当前全部角色：从已有菜单授权记录中取全部 role_id，避免依赖角色表主键列名（幂等）。
INSERT IGNORE INTO db_admin.t_sys_role_menu (`role_id`,`menu_id`)
SELECT DISTINCT rm.role_id, 1012212 FROM db_admin.t_sys_role_menu rm WHERE rm.role_id IS NOT NULL;
