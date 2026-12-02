# 同 ASIN 主图兜底回填 —— 执行报告（2026-12-01 18:17）

## 一、需求与方案
用户选择：方案 2 批量补图 + **ASIN 匹配兜底**。
- 核心思路：同一 ASIN 下已有图片的记录，直接复用其 `image` ID 回填给缺图记录（`image=NULL`），无需调 Listings API。
- 正确性依据：同 ASIN 商品主图是同一张。实测 ASIN `B0714D86CB` 的两个图片 ID 虽不同，但 `t_picture.url` 均为 `https://m.media-amazon.com/images/I/616ehsrf77L.jpg`。
- 操作范围：四站点全量可兜底记录；无同 ASIN 供体的暂不处理。

## 二、执行前统计（各站点缺图 / 可兜底 / 无供体）
| 站点 | 缺图 | 可按 ASIN 兜底 | 无供体 |
| --- | --- | --- | --- |
| 美国 ATVPDKIKX0DER | 254 | 183 | 71 |
| 加拿大 A1AM78C64UM0Y8 | 268 | 239 | 29 |
| 墨西哥 A2Q3Y263D00KWC | 259 | 232 | 27 |
| 巴西 A2EUQ1WTGCTBG2 | 264 | 233 | 31 |

## 三、执行过程
1. **单条验证**（XW-9PCZ-8NJ0 / 美国站）：`image` NULL → `2127611123087597569`；前端 API 返回图片 URL，`<img>` naturalWidth=500 真实加载成功。
2. **备份**：`outputs/image-fill-backup-20261201.txt`，886 条待回填记录（sku/marketplaceid/asin/供体 image）。
3. **批量 UPDATE**：
   ```sql
   UPDATE t_product_info t
   JOIN (SELECT asin, MIN(image) image FROM t_product_info
         WHERE image IS NOT NULL AND asin IS NOT NULL AND asin<>'' GROUP BY asin) d
     ON d.asin=t.asin
   SET t.image=d.image
   WHERE t.image IS NULL AND t.asin IS NOT NULL AND t.asin<>''
     AND t.marketplaceid IN ('ATVPDKIKX0DER','A1AM78C64UM0Y8','A2Q3Y263D00KWC','A2EUQ1WTGCTBG2');
   ```
   结果：**affected=886**（含单条验证那次共 887 条 ASIN 兜底）。

## 四、执行后验证
| 校验项 | 结果 |
| --- | --- |
| 批量 UPDATE 影响行数 | 886（与备份 886 一致） |
| 剩余缺图 = 无供体数 | 美国 71 / 加 29 / 墨 27 / 巴 31 ✅ 完全吻合 |
| 图片引用完整性 | 4 站点有图记录 2427 条，`broken_ref=0`（无悬空 image ID） |
| 前端抽查 | 4 个美国站回填 SKU `<img>` naturalWidth=500 真实加载；1 个加拿大站 SKU DB 回填正确（前端默认美国站筛选未显示，非失败） |

抽查明细：
| SKU | 站点 | API image | 前端 naturalWidth |
| --- | --- | --- | --- |
| 1A6-7W5-3CG | 美国 | 有 URL | 500 ✅ |
| 1MB-5S5-PN9 | 美国 | 有 URL | 500 ✅ |
| 2V-4UF3-L6LY | 美国 | 有 URL | 500 ✅ |
| 3I-RXLU-GDU2 | 美国 | 有 URL | 500 ✅ |
| 20-DK0X-IDA8 | 加拿大 | 有 URL（DB 正确） | 前端默认美国站筛选未显示 |

## 五、结果
- **887 条缺图记录按 ASIN 兜底回填成功**（886 批量 + 1 单条验证），前端图片正常显示。
- 保留 158 条无同 ASIN 供体的缺图记录（美 71/加 29/墨 27/巴 31），按用户决定暂不处理。
- 全程 DB 内 UPDATE，未调 Listings API、未下载图片、未改代码、未部署。

## 六、交付物
- 备份：`outputs/image-fill-backup-20261201.txt`
- 前端抽查：`outputs/image-batch-ui-verify.json`、`outputs/image-batch-ui-verify.png`
- 脚本：`scripts/db-write.py`、`scripts/verify-image-batch-ui.mjs`
