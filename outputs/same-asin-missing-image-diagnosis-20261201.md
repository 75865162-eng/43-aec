# 同一 ASIN 为何有的 SKU 没有图片 —— 诊断报告（2026-12-01 17:23）

## 一、现象
前端商品列表页（Aecob - 美国）中，同一个 ASIN `B0714D86CB` 对应多条本地 SKU：
- `MOO2`、`Y2H-W8P-U99`：**有图片**（同一张台球架图）
- `XW-9PCZ-8NJ0`：**无图片**（灰色占位图）

## 二、直接原因
图片不是按 ASIN 全局共享，而是存在**每条商品记录的 `image` 字段**（`bigint`，指向 `t_picture` 表）。API 用 `left join t_picture p on p.id=i.image` 取 `IFNULL(p.location,p.url)` 作为图片 URL。

生产库实测（美国站 `ATVPDKIKX0DER`）：

| SKU | ASIN | image（图片ID） | openDate | price | fulfillChannel |
| --- | --- | --- | --- | --- | --- |
| MOO2 | B0714D86CB | 2127611123087597569 | 2018-07-24 | 12.49 | AMAZON_NA |
| Y2H-W8P-U99 | B0714D86CB | 2127615820548694017 | 2018-07-24 | 12.95 | DEFAULT |
| **XW-9PCZ-8NJ0** | B0714D86CB | **NULL** | **NULL** | **NULL** | **NULL** |

`XW-9PCZ-8NJ0` 的 `image=NULL` → join 不到 `t_picture` → API 返回空 URL → 前端渲染占位图。

`t_picture` 表证实：MOO2 与 Y2H-W8P-U99 的图片 ID 虽不同，但 `url` 完全相同（`https://m.media-amazon.com/images/I/616ehsrf77L.jpg`）——即同 ASIN 的商品主图本来就是同一张，只是各自记录独立保存了图片引用。

## 三、为什么这条记录没有图（根因）
1. **同一 ASIN 会拆成多条本地 SKU 记录**：如 `MOO2`、`Y2H-W8P-U99`、`XW-9PCZ-8NJ0`、`amzn.gr.MOO2-...`（广告/报表反填 SKU）等，都挂在 ASIN `B0714D86CB` 下。图片与基础资料是**按 SKU 记录**存储和同步的，不随 ASIN 自动共享。
2. **`XW-9PCZ-8NJ0` 美国站是一条残缺记录**：`image / openDate / price / fulfillChannel` 全为 NULL，创建时间（2026-12-01 05:17）晚于正常同步的记录（01:38）。同一 SKU 在加拿大站（`A1AM78C64UM0Y8`）却有完整资料（openDate 2021-09-22、price 829.26）——说明**不同站点的同步/迁移质量不一致**，美国站这条未带入主图和基础字段。
3. 因此这不是前端 bug，也不是图片下载链路错误，而是**该 SKU 美国站商品记录的主图字段在同步时缺失（image=NULL）**。

## 四、影响面
全库缺失主图（`image IS NULL` 且有 ASIN 的在售商品）：

| 站点 | 缺图条数 |
| --- | --- |
| 美国 ATVPDKIKX0DER | 254 |
| 加拿大 A1AM78C64UM0Y8 | 268 |
| 墨西哥 A2Q3Y263D00KWC | 259 |
| 巴西 A2EUQ1WTGCTBG2 | 264 |

（含同一 SKU 跨站点重复，为可补图上界）

## 五、已有补图能力（未执行）
远端已合并、且线上 jar（`amazon-boot.jar`，2026-12-01 12:57 构建）已包含**自动补图框架**：
- 类：`ProductImageFillService` / `ProductImageFillController`
- 端点：`GET /amazon/api/v1/report/product/productImageFill/fill?marketplaceid=ATVPDKIKX0DER&limit=200`
- 逻辑：扫描 `image IS NULL` 且有 ASIN 的在售商品，按 SKU 调 Listings API 取主图，复用 `handlerResult` 完成图片下载落地（本地磁盘）与 `image` 回填；单条容错、限速 500ms/条。

## 六、下一步（需授权）
补图会**写生产库并下载图片到服务器磁盘**，属真实环境操作。可选：
1. 单条验证：仅对 ASIN `B0714D86CB` / SKU `XW-9PCZ-8NJ0` 补图，验证效果后再批量；
2. 按站点批量：先美国站 254 条，再其他站点；
3. 暂不补图，仅保留诊断结论。

（等待用户选择，未擅自执行写操作。）
