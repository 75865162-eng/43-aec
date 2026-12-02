# 158 条无供体缺图商品根因诊断（2026-12-01 19:xx）

## 一、用户疑问
"158 条无同 ASIN 供体的缺图商品，是图片没拉回来，还是亚马逊官方就没有（NULL）？如果是没拉回来，自愈保底应该自动拉回来才对。"

## 二、结论（分三类，不是单一原因）
158 条记录 = **68 个唯一 ASIN / 75 个 SKU**（同 ASIN 跨站点重复）。逐个用 Catalog API（`findAsinInfo` → `getCatalogItem` 按 ASIN）查亚马逊官方，结果：

| 分类 | 记录数 | ASIN数 | 含义 |
| --- | --- | --- | --- |
| **系统漏拉（官方有图）** | **75** | 47 | 亚马逊 Catalog 有 MAIN 主图，但系统库 image=NULL —— **确实是没拉回来** |
| 官方无 MAIN 图 | 46 | 11 | 亚马逊有商品，但确实没有主图 —— 无法补 |
| 官方查不到 ASIN | 37 | 10 | ASIN 已下架/删除或不在卖家目录，Catalog 返回空 —— 无法补 |

**权威证据**（Catalog API 按 ASIN 查，同一端点对照）：
- 有图 ASIN `B0714D86CB`：`data` 返回完整商品，`images` 含 `variant:MAIN` → `https://m.media-amazon.com/images/I/616ehsrf77L.jpg`
- 无图 ASIN `B07SR56DLD`：`data:[]`（空）→ 官方查不到

## 三、自愈为什么没有兜底（根因链）
1. **这些 SKU 是 FBA 库存补建的**：日志证据 `InventorySupplyServiceImpl: 由FBA库存补建商品: sku=9C-1CD9-KY4N, asin=B08XPJX21Y`。它们不是从 Listing/Catalog 正常同步来的，只在 FBA 库存报表中出现，系统用库存数据补建，所以只有 ASIN + 库存，没有图片/标题/价格。
2. **补图框架按 SKU 查，命中 NOT_FOUND**：`ProductImageFillService.fillMissingImages` 调 `captureListMatchingProduct(auth, info.getSku(), ...)` → Listings API `getListingsItem(sellerId, sku)`。这些 SKU 在亚马逊 Listings 里不存在，官方返回：
   ```json
   {"errors":[{"code":"NOT_FOUND","message":"SKU '9C-1CD9-KY4N' not found in marketplace(s) ATVPDKIKX0DER"}]}
   ```
   实测 `limit=5`：`scanned=5, filled=0, failed=4, skipped=1, null 71→71` —— 4 条 failed 全是 NOT_FOUND。
3. **框架缺 ASIN 兜底**：系统里明明有按 ASIN 查图的能力 `ProductCatalogItemServiceImpl.captureCatalogProduct(auth, asin, ...)` 和端点 `findAsinInfo`，但补图框架没用，SKU 查不到就直接 failed。
4. **定时任务的时点问题**：任务 id=276 `AEC-SYNC-IMAGE-FILL`（cron `0 55 4 * * ?`，每天 04:55）存在，但补图类是今天 12:57 才构建部署的；今天 04:55 时运行的还是旧 jar（无该端点），所以调度从未真正成功补过。部署后手动触发的那次（12:59）补了 34 条有 SKU 的，失败/跳过的就是这批 FBA 补建 SKU。

## 四、修复方案（待用户拍板）
### 方案 A：数据一次性补齐 75 条（快，治标）
- 对 47 个官方有图的 ASIN，用 `findAsinInfo` 取 MAIN 图 URL；
- 22 个图 URL 已在 `t_picture`，其中 4 个 ASIN 可纯 DB 关联 image ID 回填；
- 其余 43 个 ASIN 需下载图片落地（复用 `handlerResult` 的落地逻辑）+ 建 t_picture + 回填；
- 完成后这 75 条显示图片，剩 83 条（官方无图/查不到）确实无解。

### 方案 B：修复自愈框架（治本，需改代码+重部署）
- 改 `ProductImageFillService.fillMissingImages`：SKU 查 Listings 失败（NOT_FOUND）时，回退用 `captureCatalogProduct(auth, asin, ...)` 按 ASIN 查 Catalog 主图；
- 补图落地复用 `handlerResult`；
- 这样以后 FBA 补建的缺图商品能自动被补图框架覆盖；
- 需 commit/push/重新打包部署（用户授权后再做）。

### 方案 C：仅诊断，暂不修复

## 五、本次未做的写操作
本轮只做了只读诊断 + 一次 `limit=5` 的补图接口试调（结果 filled=0，未改变任何数据）。未改代码、未批量回填、未部署。

## 六、证据文件
- `outputs/no-donor-158.txt`：158 条清单
- `outputs/catalog-68-result.json`：68 个 ASIN 的 Catalog 查询结果（found/has_image/main_link）
- `outputs/asin-catalog-fix-plan.json`：可纯 DB 补的 ASIN→image ID 映射
- 日志：`/opt/wimoor/logs/amazon.log`（`[image-fill]`、`由FBA库存补建商品`、`NOT_FOUND`）
