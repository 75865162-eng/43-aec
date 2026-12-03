-- 修复广告表头 t_sys_query_field.title 的 UTF-8 末字节位翻转乱码（生产实测 11 行）
-- 现象：广告活动/关键词/投放报表表头显示“关键词竝价”“匹配类坋”等错字
-- 根因：非 GBK/UTF-8 错配，而是 UTF-8 末字节位翻转：
--        竝 E7AB9D -> 竞 E7AB9E；坋 E59D8B -> 型 E59E8B
-- 幂等：每条 UPDATE 带 HEX(title)=错误字节 条件，修复后 HEX 变化，重复执行自动跳过
-- 缓存：默认表头接口 getVersionFieldByUserQueryName 无 @Cacheable，改表即时生效；
--       若用户曾保存自定义版本(VersionField 缓存)，清缓存或重新登录后自动重建
-- 落位：源码级，纳入部署初始化，新店铺/重装同样生效
SET NAMES utf8mb4;

UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E9BB98E8AEA4E7AB9EE4BBB7') USING utf8mb4)
  WHERE fquery='advadgroups' AND ffield='defaultBid' AND HEX(title)='E9BB98E8AEA4E7AB9DE4BBB7';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E5BBBAE8AEAEE7AB9EE4BBB7') USING utf8mb4)
  WHERE fquery='advadgroups' AND ffield='suggestBid' AND HEX(title)='E5BBBAE8AEAEE7AB9DE4BBB7';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E58AA8E68081E7AB9EE4BBB7') USING utf8mb4)
  WHERE fquery='advcampaigns' AND ffield='bidding' AND HEX(title)='E58AA8E68081E7AB9DE4BBB7';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E585B3E994AEE8AF8DE7AB9EE4BBB7') USING utf8mb4)
  WHERE fquery='advkeywords' AND ffield='bid' AND HEX(title)='E585B3E994AEE8AF8DE7AB9DE4BBB7';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E58CB9E9858DE7B1BBE59E8B') USING utf8mb4)
  WHERE fquery='advkeywords' AND ffield='matchType' AND HEX(title)='E58CB9E9858DE7B1BBE59D8B';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E5BBBAE8AEAEE7AB9EE4BBB7') USING utf8mb4)
  WHERE fquery='advkeywords1' AND ffield='suggestBid' AND HEX(title)='E5BBBAE8AEAEE7AB9DE4BBB7';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E58CB9E9858DE7B1BBE59E8B') USING utf8mb4)
  WHERE fquery='advsearchtargets' AND ffield='targetingType' AND HEX(title)='E58CB9E9858DE7B1BBE59D8B';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E58CB9E9858DE7B1BBE59E8B') USING utf8mb4)
  WHERE fquery='advsearchterms' AND ffield='matchType' AND HEX(title)='E58CB9E9858DE7B1BBE59D8B';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E59586E59381E68A95E694BEE7AB9EE4BBB7') USING utf8mb4)
  WHERE fquery='advtargets' AND ffield='bid' AND HEX(title)='E59586E59381E68A95E694BEE7AB9DE4BBB7';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E58CB9E9858DE7B1BBE59E8B') USING utf8mb4)
  WHERE fquery='advtargets' AND ffield='expressionType' AND HEX(title)='E58CB9E9858DE7B1BBE59D8B';
UPDATE db_admin.t_sys_query_field SET title=CONVERT(UNHEX('E5BBBAE8AEAEE7AB9EE4BBB7') USING utf8mb4)
  WHERE fquery='advtargets1' AND ffield='suggestBid' AND HEX(title)='E5BBBAE8AEAEE7AB9DE4BBB7';
