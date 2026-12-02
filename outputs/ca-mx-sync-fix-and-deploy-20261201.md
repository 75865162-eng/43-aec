# CA/MX 商品发现闭环三条修复 + 合并推送 + CI 部署（2026-12-01）

## 一、背景与目标

上一轮诊断确认：CA/MX 商品数停在 2020 年前的根因是**系统只有"刷新已有商品"闭环、没有"发现新商品"闭环**——Listings 全量报表（`GET_MERCHANT_LISTINGS_ALL_DATA`）类型有定义、解析入库 service 也现成，但调度表里从未有"发起该报表"的任务，导致新 SKU 永不入库。

本轮按用户授权补齐诊断报告中的三条修复建议，合并远端新功能，统一推送 AEC 并触发 CI 部署。

## 二、三条修复（均已落地）

### 修复①：补齐 Listings 全量报表发现闭环（根治）
- 新增 `deploy/wimoor-p0/mysql-init/11-add-listings-report-task.sql`
- 幂等插入调度任务 `AEC-SYNC-REQ-PRODUCTLISTINGS`：
  - path = `requestReport/ProductListings`（ename → `reportAmzProductAllListService`，bean 映射已验证）
  - cron = `0 12 5 * * ?`（每日 5:12，错峰在结算 5:10 之后、FBA 费用 5:15 之前）
  - `isdelete=b'0'` 启用；`INSERT ... WHERE NOT EXISTS` 幂等，不碰现有任务
- `requestReport` 内部遍历每个授权的全部站点（US/CA/MX/BR），补上"发现新商品"的根链路；报表由既有 REFRESH(15min) + PROCESS(15min) 任务下载解析入库。

### 修复②：清理 175 条 NULL 脏数据
- 新增 `deploy/wimoor-p0/mysql-init/12-cleanup-null-marketplace.sql`
- 先 `CREATE TABLE IF NOT EXISTS t_product_info_null_backup_20261201 AS SELECT ...` 整行备份，再 `DELETE WHERE marketplaceid IS NULL`，最后双校验计数。
- 依据：这 175 条 name 与 US 重合、createdate 全 NULL，属历史残缺副本；MySQL 唯一键中 NULL 互不相等，既不与正常记录冲突也无业务价值。
- 幂等可重跑；报告内附回滚语句。

### 修复③：CA/MX 一次性补同步
- 新增 `deploy/wimoor-p0/backfill-listings-once.sh`，挂载到 `server-deploy.sh` health 之后：
  - marker（`/opt/wimoor/.listings-backfill-done`）幂等，仅首次部署触发
  - 登录拿 session → 调用 `requestReportIgnore/ProductListings`（`ignore=true` 跳过 6h 去重，强制立即发起）
  - `9>&-` 关闭部署锁 fd（延续上一轮 fd 泄漏修复纪律），失败只记日志返回 0，绝不影响部署主流程

## 三、远端合并与推送
- AEC 远端领先 2 个纯前端 UI 提交（MOOCY Logo、二级菜单修复），已 fast-forward 合并到本地，无冲突。
- 三条修复提交：`5207a6b2 fix(sync): 补齐CA/MX商品发现闭环三条修复`
- 推送 AEC：`2bb10667..5207a6b2 main -> main`（首次遇网络重置，重试成功）
- 推送后本地与 `aec/main` 差异 `0 0`。

## 四、CI 状态（已验证）
- 远端 `build.yml` 与本地完全一致，含全部 14 处增量改造标记（change-tier / jar-scope / rsync --checksum / .incoming）——**确认远端 CI 就是刚刚升级过的版本**。
- push 构建 run `46471745201`（#21）：Success，4m13s。变更档位识别/前端构建/后端编译/打包全部成功。
- 本次虽只改 deploy 脚本 + SQL，change-tier 判定为 full 档（deploy/scripts/SQL 变更归入 full），后端走了全量编译并产出 1.45GB jar；产物传输仍由 rsync --checksum 增量完成。

## 五、推服务器：被 Secrets 缺失挡住（待用户配置）
- CI 的 `deploy-production` job 仅在 `workflow_dispatch` 且勾选 `deploy_production` 时触发；普通 push 只构建不部署。
- 已用 workflow_dispatch 触发部署 run `46474383416`（#22）：构建 4 个 job 全部成功，**部署 job 在"检查部署凭证"步骤失败**：
  - `缺少 Secret: PRODUCTION_SERVER_HOST` / `PRODUCTION_SSH_PRIVATE_KEY`
  - AEC 仓库此前从未有过 workflow_dispatch 成功部署记录，两个生产 Secrets 从未配置。
- 因凭证加密不可读、本地部署私钥已在前序会话清理，无法自行补齐。
- **需用户配置 AEC 仓库 Secrets 后重新触发部署**：
  - `PRODUCTION_SERVER_HOST` = `43.143.28.153`（22 端口可达）
  - `PRODUCTION_SSH_PRIVATE_KEY` = 可登录服务器 root 的 ed25519 私钥
  - `PRODUCTION_SERVER_DIR` = `/opt/wimoor`（可选，有默认值）
- 配置后 workflow_dispatch 勾选 deploy_production 即可完成推服务器。

## 六、注意事项
- 修复①/② 为 SQL 迁移，随部署由 `migrate.sh` 对 db_admin / db_ai 幂等执行；脚本内 `USE` 切到目标库。
- backfill 只负责"发起"，CA/MX 数据真正入库由后续调度异步完成（报表生成通常需数十分钟），不能期望部署后立即可见。
- 未在部署前直接操作生产数据，全部通过受控的 CI 部署 + 幂等迁移落地。
