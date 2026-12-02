# 可售库存 / 7天数据 / 标题维度 排查与修复报告（2026-12-01）

## 一、可售库存全 0 ——根因已定位并修复代码

### 现象
- 商品 V3-PLG8-83A2（ASIN B07YWM7CDS，美站 ATVPDKIKX0DER），亚马逊后台现货 878（可售 760 / 入库 200 / 预留 28）。
- ERP 商品列表"可售库存"显示 `-`，点开"库存详情"弹窗：总库存/可用/预留全部 0。

### 实测证据（生产库只读查询）
| 项 | 结果 |
|---|---|
| 商品表 t_product_info 美站 SKU 数 | 555 |
| 库存表 t_inventory_report 行数 | 200（全部 isnewest=1，今晨 01:15 写入） |
| V3-PLG8-83A2 在库存表 | **无任何记录** |
| 同步进度表 getInventorySummaries | auth1: pages=1,nexttoken=NULL(11-29)；auth2: pages=1,nexttoken=悬空(12-01) |

### 根因
弹窗与列表的可售库存都取自 `t_inventory_report`（`isnewest=TRUE`）。该 SKU 在表中根本没有记录，所以 join 不到、全 0。
而库存同步 `runApi` 的实现是**每轮只拉一页**，把 `nextToken` 存库等下一轮调度续页；但 Amazon `nextToken` 有效期约 30 秒，调度间隔（每天 1:15）远大于此，翻页必然失效→catch 里重头开始→**永远只入库第一页约 200 条**。555 个商品里其余 355 个（含该 SKU）永远拿不到库存。

### 修复（已改代码，编译通过）
`InventorySupplyServiceImpl.runApi` 改为**单次调度内循环翻完所有站点的所有页**：nextToken 当次链式使用、不跨轮依赖；带 500 页安全上限防死循环；保留进度状态供观察，异常时下一轮从当前站点首页重试。

### 待办（需授权）
代码修复后需重跑一次库存全量同步（`AEC-SYNC-INVENTORY` 任务或 `/inventry/taskInventoryData`），让 555 个 SKU 的库存真正落库。这属于生产写，未擅自执行。

## 二、7天成本利润 / 访问量不对 ——根因是数据链路断，非统计口径

### 实测证据
| 数据源 | 状态 |
|---|---|
| t_amz_product_pageviews（访问量原始） | 仅 53 行，且全部停在 2026-11-22（距今 9 天未更新） |
| t_product_in_ses（7天访问量汇总） | **0 行**（汇总从未生成） |
| t_product_in_profit（7天利润） | 111 行，但 profit_week>0 的为 0 |
| t_amz_advert_report_summary（广告汇总，db_amazon_adv） | 0 行 |

### 根因
数据链路断了两层，与"统计口径/时间窗口"无关：
1. **原始数据不再拉取**：pageviews 拉取 `refreshDownload` 只有手动 HTTP 端点，没有调度任务；数据停在 11-22。
2. **汇总不再生成**：`refreshSummary()` 也只有手动端点，没有调度；所以 `t_product_in_ses` 空、7天访问量为 0。
3. 广告汇总表同样为空。

### 统计口径：按用户要求保持不变
排查中一度把 7 天窗口（-9~-2 / -8~-1 / now()-7）统一为 -7~今天，但用户明确指出"口径默认用 ERP 现状，统计口径不要改，否则广告等逻辑都会变"。**已全部回退，统计口径零改动**（git diff 已核验）。

### 待办（需授权，且不改口径）
要让 7 天数据恢复，需按现有口径补跑数据链路：先触发 pageviews 拉取（refreshDownload）→ 再触发 refreshSummary 生成汇总 → 广告汇总同理。均为生产写/触发，未擅自执行。

## 三、商品管理页新增"标题"搜索维度 ——已完成

- 前端 `products/index.vue` 搜索下拉新增"标题"（value=title）。
- 后端 `ProductInfoMapper.xml` 三处搜索块（selectDetialByAuth 两个重载 + getAsinList）新增 `title` 分支，映射 `t.name LIKE`（t_product_info.name 即 Listing 标题）。
- 第三处原有的 `name` 分支保留（趋势分析页在用），与 title 不冲突。
- 未改任何统计口径。

## 四、附带修复：访问量查询的授权过滤 bug
`AmzProductPageviewsMapper.xml` 的 findPageviews：service 传参 key 为 `amazonAuthId`（驼峰），mapper 用 `amazonauthid`（小写 d），导致 `<if>` 授权过滤永远不生效、多店铺相同 SKU 串数据。已统一为 `amazonAuthId`。此为过滤条件 bug，非统计口径。如用户认为这也属于"口径"范畴，可一并回退。

## 五、改动文件与验证
- `InventorySupplyServiceImpl.java`：库存全量翻页修复 —— 后端编译通过（EXIT=0）
- `AmzProductPageviewsMapper.xml`：授权过滤参数名 —— 随上编译通过
- `ProductInfoMapper.xml`：仅新增 title 分支（窗口零改动）—— XML 结构校验通过
- `products/index.vue`：标题下拉 —— 前端构建通过（✓ built in 1m 8s）
- 统计口径：git diff 核验零改动

未提交、未 push、未部署、未执行任何生产写操作，等待用户授权。
