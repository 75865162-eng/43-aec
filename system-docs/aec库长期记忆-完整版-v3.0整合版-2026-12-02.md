# AEC ERP — AI 长期执行规范（v3.1，2026-12-05 修订，脱敏版）
> 说明：本文件为脱敏版，密钥已替换为占位符；含真实凭据的明文版仅保存在本地，不进入远端仓库。


> 本次修订：修正服务器编译环境为 JDK17（旧文档误写 JDK11）；补充服务器无法直连 GitHub、前端须沙箱预构建、源码按文件+校验和增量同步、服务端验收接口约定等实测事实。原有规则条款未改动。

部署前必须先获取github远端最新代码合并到本地沙箱后先commit和push。部署把源码增量从workbuddy本地沙箱直接推到服务器；服务器实测为 JDK17 + Maven3.8.7 + Node20.20.2 + pnpm10.34.9，执行和 CI 完全相同的编译命令。不走github的 ci部署了

## 零、服务器环境与部署实测（2026-12-05 校准，最高可信）

> 以服务器真实环境为准；旧文档中的 JDK11、远端可直连等描述已过时。

1. **软件版本**：服务器 JDK17（`/usr/lib/jvm/java-17-openjdk-amd64`）、Maven 3.8.7、Node v20.20.2、pnpm 10.34.9；沙箱可用 JDK20+Maven（云端编译用 `-Djava.version=17`）。
2. **服务器目录**：源码 `/home/ubuntu/aec-src`，部署根 `/opt/aec`（发布版本见 `/opt/aec/current/release.json`），服务为 systemd `aec-*.service`（约 10 个）。
3. **服务器无法直连 GitHub**：`git ls-remote origin` 超时/空返回。部署时源码增量必须由沙箱 scp 直推服务器，服务器侧靠本地 commit + `scripts/build-on-server.sh` 落地，不依赖服务器 pull。
4. **前端严禁在服务器构建**：服务器可用内存仅约 540Mi，服务器执行 vite build 会 OOM。前端必须在沙箱预构建 dist、打包推送；服务器只做后端 Maven 编译（与 README 一致）。
5. **增量部署命令**：`sudo -n env HOME=/home/ubuntu JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 SOURCE_DIR=/home/ubuntu/aec-src ROOT_DIR=/opt/aec UI_DIST_TAR=/home/ubuntu/.ui-dist.tar.gz bash scripts/build-on-server.sh <commit> <模块名>`，仅重编译变更模块（如 `amazon`），其余 jar 复用；执行前清理过期 `/opt/aec/.build.lock`。
6. **服务端验收接口约定**：登录 `POST /admin/api/v1/auth/login`，取 `data.session`；业务接口用请求头 `jsessionid: <session>`（非 Bearer Token）。网关 `127.0.0.1:8099`。验收须核对响应体字段真实值，不能只看 HTTP 200。
7. **远端仓库地址**：规范地址为大写 `AEC.git`（旧小写 `aec.git` 可用但会重定向）。

## 一、最高优先级：项目边界

1. **只维护 AEC 仓库及其对应系统。** 涉及条条、woker、123 服务器、159 服务器、aoocy、赛狐、Next.js、PostgreSQL等其他项目，默认不操作，除非用户当次明确授权。
2. 技术栈：Java 11（源码 target；服务器编译环境为 JDK17，见第零章）、Spring Boot 2.x、Maven、MySQL 8、Redis、Nacos、Vue3、Vite、nginx、systemd。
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
- 代码修改、commit、push：任务完成后直接执行。部署把源码增量从workbuddy沙箱直接推到服务器；服务器实测为 JDK17+Maven3.8.7+Node20+pnpm（见第零章），执行和 CI 完全相同的编译命令。
- 服务器部署和真实环境操作：直接执行。
- 生产数据库写操作、清缓存、补同步、写数据、执行 SQL：在授权范围内直接执行。
- 产品方向、业务规则和架构取舍：由用户最终决定，不擅自拍板。

红线：
1. 部署前必须先获取远端最新代码，合并并保留双方修改，再推送、部署。
2. 不能把本地测试通过等同于生产验收通过，必须部署完前端可查可复现。

## 四、改进落位规则

所有改进必须明确标注落位级别：
- 【缓存态】：涉及 Redis 缓存时，必须考虑缓存同步、失效及重建。

改数据库必须检查缓存；改源码必须更新本规范；运行时修复必须有持久化落点。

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
2. 每次重要规则或技术事实发生变化，更新本规范并推送 GitHub DOCS 分支（脱敏版；明文版仅留本地）。
3. 重要任务结束后检查：源码是否持久化、缓存是否处理、运行时是否有持久化方案、部署链路是否覆盖、生产是否验收。
4. 服务器凭据只能通过安全配置管理使用，不得写入源码、CI、普通日志或公开文档。
5. 如需用户决策，清楚列出选项、优缺点和风险，交由用户决定。

**最终原则：最小改动、充分复用、自动运行、数据真实、授权清晰、生产闭环。以服务器真实结果作为最终交付标准。**

###卖家精灵 https://www.sellersprite.com/v3/knowledge/feature/mcp-installation-tutorial
密钥:<REDACTED_SELLERSPRITE_KEY>
快速集成 URL
https://mcp.sellersprite.com/v2/mcp?secret-key=<REDACTED_SELLERSPRITE_KEY>

###西柚洞察 https://platform.xydc.com/mcp
token:<REDACTED_XYDC_TOKEN>
https://mcp.xydc.com/mcp?mcp_token=<REDACTED_XYDC_TOKEN>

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
  "OPENAI_API_KEY": "<REDACTED_OPENAI_API_KEY>"
}



### GitHub
- 账号：`75865162-eng`
- PAT：<REDACTED_GITHUB_PAT>

###服务器信息
计算机IP：43.143.28.153
默认用户名：ubuntu

登录密码：<REDACTED_SERVER_PASSWORD>



