# 广告管理页面汉字乱码诊断报告

日期：2026-12-01

## 一、用户反馈
- "匹配类型"的"型"字是错的
- "关键词竞价"的"竞"字是错的

## 二、根因

错字**不在前端 JS、不在字体、不在广告名称数据**，而在**字段配置表** `db_admin.t_sys_query_field` 的 `title` 字段。

前端广告列表的表头/列名通过接口 `/admin/api/v1/sysQueryField/getVersionFieldByUserQueryName?queryname=advcampaigns` 从该表动态读取。抓包实证：接口返回 `"title":"动态竝价"`（错字）。

**错字性质**：UTF-8 末字节位翻转，把所有"竞/型"改成了相邻码点的生僻字：

| 错字 | 码点 | 正确字 | 码点 | 差值 |
| --- | --- | --- | --- | --- |
| 竝 | U+7ADD | 竞 | U+7ADE | +1 |
| 坋 | U+576B | 型 | U+578B | +32 |

前端 JS / 本地 dist / 广告名称表均已验证为正确字符，数据库其他广告表也无"竝"，确认是这张字段配置表的数据损坏。

## 三、全部错字清单（共 11 条）

| fquery | ffield | 当前（错） | 应为（对） |
| --- | --- | --- | --- |
| advadgroups | defaultBid | 默认竝价 | 默认竞价 |
| advadgroups | suggestBid | 建议竝价 | 建议竞价 |
| advcampaigns | bidding | 动态竝价 | 动态竞价 |
| advkeywords | bid | 关键词竝价 | 关键词竞价 |
| advkeywords | matchType | 匹配类坋 | 匹配类型 |
| advkeywords1 | suggestBid | 建议竝价 | 建议竞价 |
| advsearchtargets | targetingType | 匹配类坋 | 匹配类型 |
| advsearchterms | matchType | 匹配类坋 | 匹配类型 |
| advtargets | bid | 商品投放竝价 | 商品投放竞价 |
| advtargets | expressionType | 匹配类坋 | 匹配类型 |
| advtargets1 | suggestBid | 建议竝价 | 建议竞价 |

**检测方法**：导出该表全部 160 个 title 的二进制→UTF-8，与前端 dist 字频对照，字频为 0 的生僻字即为错字。结果只有"竝"和"坋"两类，覆盖全部 11 条，无遗漏。

## 四、备份

- 生产：`/tmp/t_sys_query_field_garbled_bak_20261201_224752.sql`（含 11 条原始值的 UNHEX 回滚语句）
- 本地：`outputs/queryfield-garbled-backup.sql`

## 五、修复方案（待授权）

用 `REPLACE` 或 `UNHEX` 精确更新 `title`：
- `竝`(E7AB9D) → `竞`(E7AB9E)
- `坋`(E59D8B) → `型`(E59E8B)

只改 `db_admin.t_sys_query_field.title` 这 11 条，不动其他任何数据。属于生产库写操作，需明确授权后执行。
