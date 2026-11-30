# CI 增量升级说明（2026-11-30）

## 背景
原部署链路每次把 10 个 Spring Boot fat jar（合计约 1.71 GB）+ 前端 dist 全量 scp 到服务器，再全量重启 10 个服务。即使只改一行前端代码也要重传 1.71 GB、全量重启。用户选择 A+B 低风险组合：增量编译 + 增量重启 + rsync 增量传输，保持 CI 统一构建/统一校验，不退回到服务器现场编译。

## 改造内容（commit 437bc897）
| 文件 | 改动 |
|---|---|
| `scripts/change-tier.mjs` | 变更识别从 fast/full 升级为 ui/svc/full 三档；服务源码映射到 systemd 服务名；controller/api/mapper 只要能唯一映射即走 svc；公共模块/pom/SQL/部署脚本/高风险语义/新增删除仍判 full；识别失败回退 full |
| `scripts/jar-scope.sh`（新增） | `plan` 决定编译范围（full/partial/reuse），`copy` 按范围汇总产物并校验 10-jar 完整 |
| `.github/workflows/build.yml` | build-backend 增加滚动 jar 缓存（key=run_id，restore 前缀），reuse 档跳过编译；release.json 写入 services；deploy 阶段 scp 改为 rsync --checksum 增量传输，稳定暂存目录 `.incoming` 作比对基线，无 rsync 回退 scp |
| `deploy/wimoor-p0/server-deploy.sh` | 读取 services/change_tier 计算 RESTART_SVCS；svc 档只重启受影响服务，ui 档不动后端，full/未知全量；回滚按相同范围；清理占用检查仍全量 |

## 协同机制
- **增量编译**：未变更模块从缓存复用字节相同的 jar，只重编受影响模块。产物始终是完整 10-jar 包，原子版本目录 + SHA256 全量校验 + 回滚链路不变。
- **增量传输**：rsync --checksum 按内容比对，未变 jar 字节相同直接跳过。1.71 GB 降为实际改动的那一两个 jar。稳定暂存目录 `.incoming` 跨版本保留作为比对基线（不匹配清理规则）。
- **增量重启**：release.json 的 services 数组驱动，ui 档零后端重启。

## 档位判定
| 场景 | 档位 | 效果 |
|---|---|---|
| 纯前端/文档改动 | ui | 不编译后端（复用缓存），不重启后端，仅前端 dist 走 rsync |
| 单/多服务源码改动 | svc | 只重编受影响模块，只重启对应服务 |
| 公共模块/pom/SQL/deploy/高风险 | full | 全量编译、全量传输、全量重启（与原逻辑一致） |

## 安全措施
- 缓存不足 10 个 jar（首次/过期/损坏）强制 full，杜绝半包。
- 未知服务名回退 full。
- 服务端无 rsync 自动回退 scp 全量。
- 所有 shell/YAML 已本地语法校验；档位判定与重启范围用真实提交与仿真验证。

## 本地验证记录
- change-tier 真实提交回放：UI版本号→ui；adv启动类→svc/amazon-adv；广告大改(含SQL/跨服务)→full。
- jar-scope：full 填满 10 个后 partial 覆盖仍保持 10 个；未知服务回退 full。
- server-deploy scope 仿真：ui→无重启；svc→指定服务；full→10 服务；unknown→全量兜底。
- `bash -n` 两脚本通过；`yaml.safe_load(build.yml)` 通过。

## 状态
本地已 commit 并推送 AEC 仓库（7f292d6d..437bc897），本地与 aec/main 一致。
**未部署**：CI 配置改动在仓库生效，服务器上的 CI 触发与 rsync 实际增量效果需在下次部署时验证。服务器需预装 rsync（缺失会自动回退 scp，功能不受影响但增量失效）。
