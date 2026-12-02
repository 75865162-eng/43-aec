-- ============================================================
-- 11-add-listings-report-task.sql
-- 目的：补齐「发现新商品」闭环的根任务——Listings 全量报表发起
-- 背景：商品刷新链路 ProductListingsItemServiceImpl.runApi() 只刷新库里
--       已存在的 pid，永远不会新增 SKU。新增商品只能靠 Listings 全量报表
--       (GET_MERCHANT_LISTINGS_ALL_DATA / reportAmzProductAllListService)。
--       该报表类型在 t_amz_report_request_type 有定义(ename=ProductListings)，
--       treatResponse 也已支持按站点写 marketplaceid，但调度表里从未有
--       "发起该报表"的任务，导致 CA/MX 自 2020 年后不再新增商品。
-- 修复：按 name 幂等插入一条 requestReport/ProductListings 调度任务，
--       requestReport 会遍历每个授权的全部站点(US/CA/MX/BR)发起报表，
--       报表由既有 REFRESH(15min)+PROCESS(15min) 任务下载解析入库。
-- 频率：每日一次，错峰 5:12（结算 5:10 之后、FBA费用 5:15 之前，广告 6:00 之前）。
-- 幂等：仅当同名任务不存在时插入，重复执行无副作用；不触碰现有任务。
-- 注意：与 08/10 保持一致 isdelete=b'0'（启用），由系统任务页统一管理。
-- ============================================================

USE db_admin;

INSERT INTO t_sys_quartz_task
 (name,fgroup,target,priority,description,cron,server,bean,method,parameter,path,isdelete,createdate)
SELECT * FROM (
  SELECT 'AEC-SYNC-REQ-PRODUCTLISTINGS' AS n,'aec-sync' AS g,'#' AS t,5 AS p,
         'Listings全量报表发起-每天(发现新商品)' AS d,'0 12 5 * * ?' AS c,
         '' AS s,'' AS b,'' AS m,'' AS pa,
         'http://127.0.0.1:8080/amazon/api/v1/report/requestReport/ProductListings' AS path,
         b'0' AS del,NOW() AS ct
) AS src
WHERE NOT EXISTS (SELECT 1 FROM t_sys_quartz_task WHERE name = src.n);

-- 校验
SELECT name,cron,isdelete,path FROM t_sys_quartz_task WHERE name = 'AEC-SYNC-REQ-PRODUCTLISTINGS';
