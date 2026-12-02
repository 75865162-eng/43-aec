-- ============================================================
-- 10-add-report-request-tasks.sql
-- 目的：补齐报表类落地页的"申请报表"调度任务
-- 背景：08-scheduler-tasks.sql 只配了 订单/库存/结算 3 个 requestReport 任务，
--       t_amz_report_request_type 里其余 30+ 种报表（FBA费用/退货/流量/促销/FBM退货/
--       赔偿/跟卖/EPR等）虽有 bean 处理类与落地表，但无定时任务去申请，导致对应表为 0。
-- 修复：按 name 幂等追加 requestReport 任务（不删除、不影响现有 21 个任务）。
-- 频率：报表按天生成，错峰到凌晨 5:15 之后、广告任务(6:00)之前，每日一次。
-- 幂等：仅当同名任务不存在时插入；重复执行不会产生重复任务。
-- 注意：需与 08 保持一致 isdelete=b'0'（启用）。上线后由系统任务页统一管理。
-- ============================================================

USE db_admin;

-- 采用 INSERT ... WHERE NOT EXISTS 保证幂等，不触碰已有任务
INSERT INTO t_sys_quartz_task
 (name,fgroup,target,priority,description,cron,server,bean,method,parameter,path,isdelete,createdate)
SELECT * FROM (
  SELECT 'AEC-SYNC-REQ-FBAFEE' AS n,'aec-sync' AS g,'#' AS t,5 AS p,'FBA费用报告发起-每天' AS d,'0 15 5 * * ?' AS c,
         '' AS s,'' AS b,'' AS m,'' AS pa,'http://127.0.0.1:8080/amazon/api/v1/report/requestReport/FbaFeeReport' AS path,b'0' AS del,NOW() AS ct
  UNION ALL SELECT 'AEC-SYNC-REQ-FBALONGSTORAGE','aec-sync','#',5,'FBA长期仓储费报告发起-每天','0 20 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/FbaLongTermStorageFeeReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-FBARETURNS','aec-sync','#',5,'FBA退货报告发起-每天','0 25 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/FBAReturnsReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-FBMRETURNS','aec-sync','#',5,'FBM退货报告发起-每天','0 30 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/FBMReturnsReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-TRAFFIC','aec-sync','#',5,'流量报告发起-每天','0 35 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/SalesAndTrafficBusinessReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-PROMOTION','aec-sync','#',5,'促销报告发起-每天','0 40 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/PromotionsPerformanceReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-COUPON','aec-sync','#',5,'优惠券报告发起-每天','0 45 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/CouponsPerformanceReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-REIMBURSE','aec-sync','#',5,'赔偿报告发起-每天','0 50 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/FbaReimbursementsFeeReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-EPR','aec-sync','#',5,'EPR月报发起-每天','0 58 5 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/EPRMonthlyReport',b'0',NOW()
  UNION ALL SELECT 'AEC-SYNC-REQ-FEEDBACK','aec-sync','#',5,'卖家反馈报告发起-每天','0 2 6 * * ?','','','','','http://127.0.0.1:8080/amazon/api/v1/report/requestReport/FeedbackReport',b'0',NOW()
) AS src
WHERE NOT EXISTS (SELECT 1 FROM t_sys_quartz_task WHERE name = src.n);

-- 校验
SELECT name,cron,path FROM t_sys_quartz_task WHERE name LIKE 'AEC-SYNC-REQ-%' ORDER BY name;
