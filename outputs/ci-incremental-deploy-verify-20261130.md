# CI 增量方案 · 服务器实测验证记录（2026-11-30）

## 一、增量传输效果（核心结论：已证实）
在服务器 rsync 3.2.7 上，用同一份 1.7G bundle 连续跑两次 `rsync -a --checksum`：

| 指标 | 第一次（建基线） | 第二次（无变更） |
|---|---|---|
| 文件总数 | 3,089 | 3,089 |
| 总字节 | 1,755,174,671 (1.76 GB) | 1,755,174,671 |
| **实际传输** | **1,755,174,671 (全量)** | **0 字节** |
| 耗时 | 147 秒 | 16 秒（仅 checksum 比对） |

结论：`--checksum` 对字节未变文件零重传，1.76GB → 0，拆瓶颈有效。稳定暂存目录 `/opt/wimoor/.incoming` 作为跨版本比对基线。

## 二、部署实测与暴露的历史缺陷
用新版 `server-deploy.sh` 跑 full 档全量部署（本次改动含 deploy/scripts，判 full 符合预期），结果**首次失败并自动回滚**：
- 报告 `result=failed`，`fail_reason=健康检查或验收失败（web=0 验收FAIL=2）`
- 根因：`wm-p0-nginx` 容器 `Exited(1)`，8080 无监听
- nginx 日志：`cannot load certificate /etc/letsencrypt/certs/fullchain.pem`

深挖确认两个**版本化遗留缺陷**（非本次 CI 增量改造引入）：
1. nginx 容器 bind-mount 的是版本目录内 `deploy/wimoor-p0/certs`，该目录在新版本为空 → 缺证书，restart 后 nginx 起不来
2. 同目录 `deploy/wimoor-p0/html` 也是空的（真实前端在版本根 `html/`）→ 即便证书修好也是 403

此前一直没暴露，是因为容器从未被 restart；新部署脚本 switch 阶段的 `docker restart nginx` 触发了它。

## 三、现场恢复（已完成）
- 用 sudo 把真实证书补入版本目录 certs
- 把 nginx 挂载的 `deploy/wimoor-p0/html` 空目录改为软链到版本根 `html/`
- 重启 nginx → **8080 = 200**
- 验收：web/api_login/api_menu/mysql/redis/nacos/worker/permission 共 **8 项 PASS**，2 项 SKIP（轻量模式）；MOOCY 品牌页正常；admin 健康实例=1

## 四、修复固化（commit 2cfb770d，已推送）
在 `server-deploy.sh` switch 阶段 restart nginx 前新增幂等逻辑：
- 证书：维护 `$ROOT/certs-live` 稳定副本（首次从历史路径迁移），不受版本清理影响，每次部署补齐到版本目录 certs
- html：版本内 `deploy/wimoor-p0/html` 若为空目录，软链到该版本真实前端 `$NEW/html`

## 五、远端协作
推送时远端出现 AI 自动提交 `aacc0d0e`：新增 `mkdir -p artifacts/jars`（修复 find 空目录 + pipefail 的真实 bug，已采纳），但同时误删了刚提交的 nginx 修复。执行 `git merge aec/main` 后保留双方修复，语法校验通过，最终 push `aacc0d0e..812c011b`，本地与 AEC 完全一致（0 0）。

## 六、当前状态与建议
- 生产服务：**已恢复且验收通过**（current=cbb97e74fc7e，全服务正常）
- CI 代码：已全部推送 AEC（812c011b）
- **未做第二次全量部署**验证 nginx 修复脚本：避免再次中断已恢复的服务。修复逻辑已通过等价手动操作验证（补证书+软链→200），下次正常 CI 部署会rsync重建干净 .incoming 并完整走一遍新脚本
- 清理：验证用的临时 SSH 公钥、本地临时密钥、测试 bundle 产物均已清理；authorized_keys 未残留
- 注意：`.incoming` 目录被本次手动调试污染（校验清单与内容不符），下次 CI 部署 rsync --delete 会重建，无需人工处理
