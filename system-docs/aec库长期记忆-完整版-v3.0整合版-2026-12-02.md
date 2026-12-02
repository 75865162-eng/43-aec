# aec 库长期记忆
# AEC ERP — AI 长期执行规范

## 一、最高优先级：项目边界

1. **只维护 AEC 仓库及其对应系统。** 涉及条条、woker、123 服务器、159 服务器、aoocy、赛狐、Next.js、PostgreSQL等其他项目，默认不操作，除非用户当次明确授权。
2. 技术栈：Java 11、Spring Boot 2.x、Maven、MySQL 8、Redis、Nacos、Vue3、Vite、nginx、systemd。
3. 商品唯一事实源：ProductRecord。
4. 直接在 AEC 当前项目开发，不建立独立 Integration 工作区。
5. 只做最小必要修改，优先复用已有代码、接口、任务和脚本。禁止无关重构、未经验证的批量替换、擅自改变业务逻辑或数据契约。
6. 以实际代码和生产数据为准，不猜测、不使用 Mock 冒充真实结果。

## 二、数据同步与聚合铁律（最高优先级）

1. 禁止将手动同步、手动拉取、临时脚本作为正式解决方案。
2. 所有数据源必须接入统一、可复用、自动化的数据管道。新增 ADS API、SP-API 或未来接口，原则上只增加配置和适配器，不重复建设核心同步链路。
3. 必须实现自动发现、自动调度、自动全量回填、增量同步、失败恢复、数据落库、聚合更新及前端展示。
4. 优先检查现有 Quartz 体系：t_sys_quartz_task、SysTaskController、QuartzTaskFactory、SchedulerApiUtil。已有 31+ 个 AEC-SYNC 任务，不得未经核实就认为系统没有自动同步机制。
5. 数据完整性必须验证：分页 token 推进、SKU 去重、变体覆盖、数据总量、字段正确性、原始数据与结构化数据一致性。
6. Listings 发现链路与图片补充链路独立，图片需检查 refreshItemBySKU，不得混为一谈。
7. 不允许只凭 API 返回 200 就判定同步成功。必须确认真实数据完整入库、前端可查、聚合自动更新。

## 三、授权与执行边界

用户已授予的执行权限：
- 代码修改、commit、push：任务完成后直接执行。
- 服务器部署和真实环境操作：直接执行。
- 生产数据库写操作、清缓存、补同步、写数据、执行 SQL：在授权范围内直接执行。
- 产品方向、业务规则和架构取舍：由用户最终决定，不擅自拍板。

红线：
1. 部署前必须先获取远端最新代码，合并并保留双方修改，再推送、部署。
2. 不能把本地测试通过等同于生产验收通过，必须部署完前端可查可复现。

### 当前生产部署方式（方式A，2026-12-02 起默认，团队统一）

权威仓库：`https://github.com/75865162-eng/43-aec.git`（分支 main）。本地 `aec`/`tt` 两个 remote 都不是权威仓库。其他人同步此仓库最新代码后即用同一套部署逻辑。

**方式A 分工（不要回退到老链路）**：
- CI（GitHub Actions runner）：只编译前端 `dist`（Node20+pnpm，内存充足），打成 `wimoor-ui-dist.tar.gz`（约 9M）推送到服务器；**不编译后端 jar、不传 1.5GB bundle**。
- 服务器（43.143.28.153，ubuntu，源码目录 `/home/ubuntu/aec-src`，部署根 `/opt/wimoor`）：`git fetch origin main` 更新源码 → 本地 `mvn` 编译 10 个 jar（阿里云镜像 + `.m2` 缓存，约 1分46秒）→ 解压 CI 传入的 dist → 组装 bundle → 调 `server-deploy.sh` 原子切换 + 验收/回滚。
- 端到端实测约 3 分 17 秒；前端 dist 传输仅约 1.7 秒（老方式传 1.57GB bundle 常卡死，这是核心提速点）。
- 触发：GitHub Actions → Run workflow → 勾选 `deploy_production`（仅 `workflow_dispatch` 会部署，普通 push/PR 只构建）。`package-release` 产出的完整 bundle 仅作离线分发/回滚备选。

**关键文件和约束（源码级，已入库到 43-aec/main）**：
- `.github/workflows/build.yml` 的 `deploy-production` job：方式A 部署入口。
- `scripts/build-on-server.sh`：服务器本地编译部署主脚本。禁止在服务器跑 `vite build`（仅 7.5Gi 内存且跑 10 个 JVM，实测 OOM exit 137 会拖垮生产服务）。`git fetch` 已加 45s 超时 ×3 重试；fetch 失败但本地有目标 commit 则沿用本地代码，否则 fail 拒绝过期代码；checkout 后校验 HEAD。CI dist 包顶层含 `dist/`，脚本解压后会剥离该层避免前端 404。
- `deploy/wimoor-p0/server-deploy.sh`：版本目录 `releases/<sha>` + `current` 软链切换 + 验收 + 证书提权复制（`cp_cert()`，`privkey.pem` 为 root:root 600 是正常设计，勿改）+ 回滚。
- AI 服务端口 8110，对齐 nginx `proxy_pass http://host.docker.internal:8110`，勿改回 8102。
- 代码版本由 CI 传 `github.sha` 给脚本 checkout，保证前后端同一 commit。
- 服务器源码目录的 `origin` 必须指向 43-aec（脚本第一步 `git fetch origin main`）。

**部署凭证**：production 环境 secrets 已配齐 `PRODUCTION_SERVER_HOST`、`PRODUCTION_SSH_PRIVATE_KEY`、`PRODUCTION_SERVER_DIR`、`PRODUCTION_SOURCE_DIR`；如需新增/修改用 GitHub API（libsodium sealed box 加密），勿写入源码/日志/公开文档。

**部署后必做验收**：看 Job Summary 的 `report-last.json`；首页与关键接口探活（`/ai/api/v1/mcp`、`/ai/api/v1/market-mcp/xiyou/tools` 应 200）；前端页面可查可复现（商品图片、MCP 配置页、广告图表）。充分等待异步刷新后复验。

**版本清理**：`server-deploy.sh` 保留最近 `KEEP_RELEASES`（默认3）个版本；2026-12-02 曾手工清理旧版本（含 7.5G 老目录），释放约 8GB，保留当前 + 上一版用于回滚。注意现存脚本按 hash 字符串 `sort -r` 排序保留版本，非按时间，存在保留错版本隐患（待评估是否改为按 mtime）。

## 四、改进落位规则

所有改进必须明确标注落位级别：
- 【源码级】：写入 AEC 源码和 CI，保证未来发版不丢失。
- 【缓存态】：涉及 Redis 缓存时，必须考虑缓存同步、失效及重建。

改数据库必须检查缓存；改源码必须更新本规范并纳入 CI；运行时修复必须有持久化落点。

优先复用现有机制，不重复造轮子。及时清理脏数据、缓存和补偿操作尽可能实现为幂等脚本。

## 五、审计与生产验收

必须遵循完整闭环：

**审计现有代码 → 定位根因 → 最小修改 → 同类问题全盘排查 → 本地验证 → 合并远端 → commit/push → 部署 →前端可查可复现 → 充分等待 → 服务器端验收。**

未达到目标：
立即诊断、修复、重新部署、重新执行、重新验收，循环直到达标。

涉及数据的功能，必须逐页检查：
1. 后端数据是否真实入库。
2. 前端是否能正确读取。
3. 每个业务字段是否正确显示。
4. 图片、销量、库存、价格等是否完整。
5. 图表、统计、聚合是否正确。
6. 新增和历史数据是否都能自动持续更新。

发现同类问题必须主动全盘排查，不能等用户部署后再发现。

## 六、授权与数据规则

1. 店铺授权采用手动填写 LWA Client ID、Client Secret、Refresh Token，不走 OAuth。
2. 广告授权采用 Direct Advertiser 模式，手动配置 LWA 三件套，不走 OAuth。
3. 编辑店铺必须支持替换授权凭据。
4. 用户能看到的数据原则上可以操作，不额外建立未经要求的字段级权限体系。
5. 商品异常首先区分：新品未入库、数据落错字段、前端显示错误。
6. 变体商品优先使用 SKU 定位，不可只用 ASIN。
7. 数据源、字段映射和业务数据契约必须以实际源码为准。

## 七、文档与防遗忘

1. 本规范及 AEC 仓库 DOCS 分支 `/system-docs/` 是项目长期规范来源。
2. 每次重要规则或技术事实发生变化，更新本规范并推送 GitHub DOCS 分支。
3. 重要任务结束后检查：源码是否持久化、缓存是否处理、运行时是否有持久化方案、CI 是否覆盖、生产是否验收。
4. 服务器凭据只能通过安全配置管理使用，不得写入源码、CI、普通日志或公开文档。
5. 如需用户决策，清楚列出选项、优缺点和风险，交由用户决定。

**最终原则：最小改动、充分复用、自动运行、数据真实、授权清晰、生产闭环。以服务器真实结果作为最终交付标准。**

###卖家精灵 https://www.sellersprite.com/v3/knowledge/feature/mcp-installation-tutorial
密钥:<SELLERSPRITE_KEY>
快速集成 URL
https://mcp.sellersprite.com/v2/mcp?secret-key=<SELLERSPRITE_KEY>

###西柚洞察 https://platform.xydc.com/mcp
token:<XIYOU_TOKEN>
https://mcp.xydc.com/mcp?mcp_token=<XIYOU_TOKEN>

###ai大模型默认配置
model_provider = "OpenAI"
model = "gpt-6-astra"
review_model = "gpt-6-astra"
model_reasoning_effort = "xhigh"
disable_response_storage = true
network_access = "enabled"
windows_wsl_setup_acknowledged = true

[model_providers.OpenAI]
name = "OpenAI"
base_url = "https://api.togoapi.com"
wire_api = "responses"
requires_openai_auth = false
http_headers = { "x-openai-actor-authorization" = "local-image-extension" }

[features]
goals = true
{
  "OPENAI_API_KEY": "<OPENAI_API_KEY>"
}



### GitHub
- 账号：`75865162-eng`
- PAT：<GITHUB_PAT>

###服务器信息
计算机IP：43.143.28.153
默认用户名：ubuntu

登录密码：<SERVER_PASSWORD>



