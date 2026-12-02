# 广告图表 SQL `ONLY_FULL_GROUP_BY` 报错修复与部署报告

日期：2026-12-01
服务：`wimoor-amazon-adv`（独立 jar）

## 一、问题

前端广告页面报错：

```
Expression #1 of SELECT list is not in GROUP BY clause and contains nonaggregated column 'db_amazon_adv.v.bydate' ... incompatible with sql_mode=only_full_group_by
Mapper: AmzAdvAdgroupsMapper.xml  getAdgroupChart
```

## 二、根因

生产库 `sql_mode` 含 `ONLY_FULL_GROUP_BY`。`get*Chart` 方法的 Daily 分支：

- SELECT 端：`date_format(v.bydate,'%m-%d') bydate`
- GROUP BY 端：`date_format(v.bydate,'%y-%m-%d')`

**两者表达式不一致**，违反 `ONLY_FULL_GROUP_BY`，触发 MySQL 1055 错误。Weekly 分支同样问题。

这不是单点故障，而是**一批复制后漏改的同类 bug**：精确排查出 **14 个 chart 方法、13 个 xml 文件、共 30 处**（Daily 15 + Weekly 15）。同仓库 `getCampaignChart` 两者都用 `%m-%d` 是正确范例。

## 三、修复

**口径**：把 30 处 `group by ... '%y-%m-%d'` 对齐为 `'%m-%d'`，与 SELECT 端一致、与项目既有正确写法一致、前端展示格式不变。

| 文件(sb) | 处数 | 文件(sd) | 处数 | 文件(sp) | 处数 |
| --- | --- | --- | --- | --- | --- |
| AmzAdvAdgroupsHsaMapper | 2 | AmzAdvAdgroupsSDMapper | 2 | AmzAdvAdgroupsMapper | 2 |
| AmzAdvAdsHsaMapper | 2 | AmzAdvCampaignsSDMapper | 1 | AmzAdvKeywordsMapper | 4 |
| AmzAdvCampaignsHsaMapper | 1 | AmzAdvProductTargeSDMapper | 2 | AmzAdvProductTargeMapper | 2 |
| AmzAdvKeywordsHsaMapper | 4 | AmzAdvProductadsSDMapper | 2 | AmzAdvProductadsMapper | 2 |
| AmzAdvProductTargeHsaMapper | 2 | | | AmzAdvReportTargetQueryMapper | 2 |

- 只改 group by 行，30 insertions / 30 deletions，零残留 `%y-%m-%d`。
- commit：`560b4a6c`；merge 远端 14 提交（仅 SnapshotMapper，无冲突）；已 push `aec/main`。

## 四、验证

### 1. 生产库 SQL 层
- 修复前写法：`ERROR 1055 (42000)` 精确复现。
- 修复后写法：正常返回（`11-23 80798`、`11-24 72245`、`11-25 74443`）。

### 2. 端到端接口（生产，调度 token）
| 场景 | 结果 |
| --- | --- |
| SP / Daily | code=200，一切ok，无 1055 |
| SP / Weekly | code=200，一切ok，无 1055 |
| SP / Monthly | code=200，一切ok，无 1055 |
| ALL / Daily | code=200，一切ok，无 1055 |

返回真实数据：`labels=[11-20..11-28]`、`listdata1=[0,0,0,73888,65201,64935,62105,91990,80133]`。

## 五、部署

- 打包：`mvn -pl wimoor-amazon-adv/amazon-adv-boot -am package -DskipTests`，删除旧 jar 后重打，jar 内 mapper 已确认含修复、无残留。
- 生产 jar：`/opt/wimoor/releases/4104d0aaae47/jars/amazon-adv-boot.jar`（target 内为软链指向它）。
- 备份：`amazon-adv-boot.jar.bak-groupby-20261201_215518`。
- 替换 + `systemctl restart wimoor-amazon-adv`，服务 active、加载新 jar、无启动异常。

## 六、影响面

- 仅改 14 个 mapper xml 的 group by 表达式，无 Java 代码、无数据、无配置变更。
- 修复覆盖 SP/SB/SD 全部广告类型的 adgroup/campaign/keyword/productTarget/ads/reportTargetQuery 图表。
- 回滚：用上述 .bak jar 替换并重启即可。
