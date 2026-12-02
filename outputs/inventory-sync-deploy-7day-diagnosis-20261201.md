# 库存同步修复部署 + 7天数据链路诊断报告（2026-12-01）

## 一、执行背景
用户授权第一（可售库存全0）、第二（7天数据不对）两项生产写操作。纪律要求：统计口径不改、部署前先推 GitHub、commit/push/部署需授权。

## 二、第一项：可售库存全0 —— 已端到端修复并验证 ✅

### 部署链路
1. 本地重打包 amazon-boot.jar（含库存翻页修复 + 参数名修复 + 标题维度），并合并 AEC 远端新提交 `31378a98`（评论分析占位符容错 JSON.java）——两者无文件交集，干净合并。
2. 统计口径核验：git diff 确认时间窗口/sales7/profit 公式零改动。
3. 提交 `f575e70e` + merge `6d8e3380`，推送 AEC：`31378a98..6d8e3380`。本地与 aec/main 差异 0 0。
4. 服务器部署机制澄清：实际生效的是 systemd override.conf，服务加载 `releases/cbb97e74fc7e/jars/amazon-boot.jar`（非 current 软链路径）。备份旧 jar 为 `.bak-inventory-fix-20261201`，原子替换新 jar，重启 wimoor-amazon，05:16:29 Started 正常。

### 触发与验证
- reset 当前 auth（2126376047930757122）库存进度 → 触发 `taskInventoryDataByAuth`。
- 修复后的 runApi 单次调度内循环翻完所有站点所有页（siteProgress 3/4、4/4，每站12页，共48页），进度 `progress=done, pages=48, nextToken=NULL` —— 旧代码永远只拉第一页的问题根治。
- 库存表 `t_inventory_report`：**200 行 → 2312 行**。
- 目标 SKU `V3-PLG8-83A2`：**0 条 → 4 条**。
- 弹窗端点 findFBA 实测返回：FBA-美国，可售 759、预留 145、总库存 1105 —— **不再是全0**。

## 三、第二项：7天数据不对 —— 链路诊断完成，卡在字段映射（待用户拍板）⏳

### 已做的补数动作
- 触发 `refreshDownload` + `refreshSummary`，`t_product_in_ses` 汇总 **0 行 → 2585 行**。
- 但 `session_day7` 全部为 NULL（2585 行无一有值）。

### 根因（实测）
- pageviews 原始表 `t_amz_product_pageviews` 停在 **2026-11-22**（53行，9天没更新）。
- **pageviews 表的 `sku` 列实际存的是 ASIN**（如 B071DVKYNT、B072HNK8LB），而汇总 SQL `updateBySessionRpt` 按 `i.sku = v.sku` join —— 实测匹配 **0 个**商品，故 session_day7 全 NULL。
- 若按 `asin` join，可匹配 67/69 条并算出合理值（case1=1565、TI-5QWY-4W4Y=581 等）。

### 报表补申请尝试
- 申请了 2026-11-30 单日流量报表 `GET_SALES_AND_TRAFFIC_REPORT`（记录 id 86-88），但 status 一直 NULL，未自动完成生成+下载入库（调度链路未覆盖到该报表处理）。
- MySQL 容器 CURDATE()=2026-11-30（UTC），宿主机 GMT+8 已是 12-01，存在时区差但不影响窗口判断。

### 待用户拍板（因涉及统计/映射逻辑，按纪律不擅改）
1. 是否允许把 `updateBySessionRpt` 的 join 从 `i.sku=v.sku` 改为 `i.asin=v.sku`（pageviews 的 sku 实为 ASIN）？这是让 7 天访问量真正显示的关键，但会改变汇总数值（等同口径变更）。
2. 是否允许给流量报表补一个定时调度（申请→刷新状态→处理下载→refreshSummary），让 pageviews 不再停在 11-22？这属于新增调度，也会改变数据。

> 用户此前明确"统计口径不要改"，故上述两项均未执行，等待明确授权。

## 四、第三项：标题维度（上一轮已完成，随本次一并部署）✅
商品管理页搜索下拉新增"标题"选项；后端三处搜索块映射 t.name LIKE。已随本次 jar + 前端构建部署。

## 五、产物与状态
- 代码：全部 commit+push 到 AEC main，本地与 aec/main 0 0，工作区无已跟踪改动。
- 生产：7 个核心服务正常，wimoor-amazon 新 jar 运行中，库存数据已落库。
- 备份：服务器旧 jar `.bak-inventory-fix-20261201`，可回滚。
