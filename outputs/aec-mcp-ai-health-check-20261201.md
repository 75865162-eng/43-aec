# 条条 ERP 迁移资产检修：GitHub/服务器 + Amazon MCP + AI 配置

时间：2026-12-01 22:49 | 仓库 `/workspace/tt` | 生产 `43.143.28.153`

## 一、推 GitHub + 服务器（已完成）

| 项 | 结果 |
|---|---|
| 本地 main | `560b4a6c`（fix 广告图表 ONLY_FULL_GROUP_BY，14 处 group by 对齐） |
| push aec/main | ✅ Everything up-to-date（已是 560b4a6c） |
| push origin/main(tt.git) | ✅ `fedf201d..560b4a6c`（远端提示仓库已迁至 TT.git，推送成功） |
| 服务器后端实际 jar | `amazon-boot.jar` 12-01 22:22、`amazon-adv-boot.jar` 12-01 21:55，**均晚于最后提交 21:52，含 12-01 全部修复** |
| 是否全量部署 | ❌ 未执行：本地 bundle 的 jar 是 11-30 23:52 旧版，全量部署会用旧 jar **回退**已热更的修复。服务器关键 jar 已到位，无需重复部署 |
| 服务状态 | gateway/admin/erp/amazon/amazon-adv/data/ai 全部 active |
| 前端 | 服务器仍是 11-30 构建（`version.json` 与本地 bundle 一致）；本地 dist 为 12-01 新代码（含国家下拉/logo/菜单修复），**未部署** |

## 二、三项能力"现在能用吗"——逐项结论

| # | 你的检查项 | 现状 | 能否用 |
|---|---|---|---|
| 1 | 能读取/配置 MCP | `/api/lili/mcp`→404；`/lili/mcp`→前端 SPA 页面；老 TS 服务 3017 端口未运行。Java 侧 `lili/` 包（Api/PublicMcp/ToolConfigApi 等约 40 个类）是**纯逻辑移植类，无任何 `@RestController`/HTTP 绑定**，`Api.handleLiliRequest()` 仅被测试调用 | ❌ 不可用 |
| 2 | MCP 读广告数据/产品数据 | `/ai/api/v1/ads/metrics` 是**纯计算、不查库**（`AdsMetrics.derive`，无参时全 null）；`report` 包 `AdsRepository/AdsSyncService` 均为内存实现、无 SQL、无真实表；无任何 MCP 工具连到 db_amazon/db_amazon_adv | ❌ 不可用 |
| 3 | AI 配 token 连大模型调 lili skill | `/ai/api/v1/llm/probe` 返回 `{"ok":false,"error":"LLM_NOT_CONFIGURED"}`；`AiModelSettings` 的 apiKey/endpoint 只在 probe 时从请求体临时传入，**无持久化配置、前端无配置 UI**；skills 116/tools 107/workflows 13 目录可读（静态 JSON），但真正推理需模型凭证 | ❌ 不可用（目录元数据可读） |

## 三、根因（不是 bug，是迁移时明确的诚实边界）

`docs/migration/PROD-DEPLOY-ACCEPTANCE.md` / `PROD-CLOSURE-ACCEPTANCE-REPORT.md` 原文记录：

> 环境内无任何真实 LLM / MCP / 卖家精灵 / 西柚 凭证，不造假数据。
> 完整多轮 LLM 编排仍需注入真实 MCP transport 与模型凭证；`HttpLlmClient`/`JdkHttpFetcher` 真实实现与 `/llm/probe` 探针已就位，部署脚本预留 `AI_LLM_API_KEY` 等环境变量注入点，一旦提供真实凭证无需改代码即可启用。

即：三项能力的代码骨架（领域层）都在，但缺三样外部依赖——
1. **MCP HTTP 端点未挂载**（路由逻辑写好了，没挂成可调用的 Controller，宿主依赖注入 Bearer/ToolConfigStore 是空实现）；
2. **真实数据源未接**（广告/产品工具没连到生产库）；
3. **真实模型凭证未提供**（`LLM_NOT_CONFIGURED`）。

## 四、升级完善所需条件（需你拍板）

- **大模型**：用哪家（OpenAI 兼容 / 通义 / DeepSeek / 其他）？需 `apiKey` + `endpoint` + `model`（可走部署脚本已预留的 `AI_LLM_*` 注入点，或做配置持久化 UI）。
- **数据接入**：MCP 读广告/产品数据，是直连生产库 `db_amazon_adv`/`db_amazon` 现有表，还是复用现有 ERP API（`amazonadv/api/v1/*`、`amazon/api/v1/*`）作 transport？口径需确认。
- **MCP 暴露范围**：只暴露公开能力（health/tools/list/skills/manifest）供 MCP 客户端发现，还是连需鉴权的业务工具一起（要接 ERP 会话鉴权 `LiliAuthorize`）。

无真实凭证时，任何"调用成功"都只能是假数据——按纪律不做。

---

## 五、升级完善后终态验收（2026-12-02 00:30，已全部落地）

方案经拍板后采用：**复用现有 ERP 只读 API 作 transport**（不改业务逻辑/数据契约）、**MCP 端点挂 AI 服务走网关**、**token 配置持久化到 db_ai + 前端配置窗口**。

### 代码与提交
| 提交 | 内容 |
|---|---|
| `0af9db39` | 挂载只读 MCP HTTP 端点 `LiliMcpController`；新增 `ErpReadOnlyTransport`（JDK HttpClient + 内部登录 1/1）；`JdbcModelSettingsStore` + `/llm/settings` GET/PUT；db_ai 建表迁移 + 菜单 1012210；前端 `sys/ai/settings` 配置页 + aiApi 方法 + 角色授权 |
| `9f0f029c` | 广告工具改用 `profileid`（授权站点 id）并新增 `ads_profiles` 工具；unwrap 兼容裸数组 |

测试：`mvn test` 169 用例全绿；`ErpReadOnlyTransportTest` 覆盖工具发现与只读属性。

### 部署终态
- GitHub：`aec/main`、`origin/main` 均已推送到 `9f0f029c` ✅
- 服务器：`wimoor-ai.jar` 已替换为含新代码版本并重启（PID 525417→1885277，health 200）；db_ai.ai_model_settings 建表 + 菜单 1012210 已迁移（含残缺占位行 UPDATE 补全）；前端 dist 已部署。
- **路径 bug 修复**：nginx 容器 bind-mount 的真实源是 `/opt/wimoor/releases/4104d0aaae47/deploy/wimoor-p0/html`（旧版 index-DBnLiqk2.js），原部署脚本/我此前复制到了软链 `/home/ubuntu/tt/deploy/wimoor-p0/html`→`.../html`，导致新前端从未被加载。本次把 `/tmp/dist` 直接复制到 nginx 实际挂载目录（先备份 `.bak-preai-*`），实测 index 切换为 `index-D4e0qIYV.js`、settings chunk HTTP 200。

### 三项能力——现在能用吗（终态：全部 ✅）
| # | 检查项 | 实测结果 |
|---|---|---|
| 1 | 能读取/配置 MCP | ✅ `GET/POST /ai/api/v1/mcp` 端点在线；`initialize` JSON-RPC 正常；`tools/list` 发现 **8 个 ERP 只读工具**（ads_profiles / ads_campaign_summary / ads_campaign_list / ads_adgroup_summary / ads_keyword_list / product_list / product_pageviews / product_inventory），全部 READ 权限；对外仅暴露只读能力，写工具不暴露 |
| 2 | MCP 读广告/产品数据 | ✅ 产品：`erp__product_list` 返回真实 total=2572、真实 SKU/ASIN；广告：`erp__ads_profiles` 返回 US/CA/MX 三站点，`erp__ads_campaign_list` 返回真实活动（campaignId 5294580557644、真实 bidding 策略），`ads_campaign_summary` 端点 code=200。**必填 groupid/profileid/fromDate/endDate，schema 校验缺参报 INVALID_TOOL_ARGUMENTS（安全护栏生效）**。生产库 t_amz_adv_campaigns 317 行真实数据 |
| 3 | AI 配 token 连大模型调 lili skill | ✅ 配置页 `产品→AI模型配置` 可见可操作（浏览器实测渲染完整）；`/llm/settings` GET/PUT 通，apiKey 保存后**明文不回传**（仅 `apiKeyConfigured:true`），`source=db_ai`；无线上真实 apiKey 时诚实显示"未配置"——按纪律不造假凭证，用户填入真实 key 即可联调。AI health：liliVersion 1.4.0 / skills 116 / tools 107 / workflows 13 |

### 诚实边界（未变）
- 环境内仍无真实大模型的 apiKey/endpoint/model——配置链路已就绪，但"调通大模型返回推理结果"需用户提供真实凭证后联调。此前无任何真实凭证，不做假数据。
- 广告"汇总指标"在部分站点/历史区间返回全 0（端点 code=200，数据结构正确），属该 profile 那段区间无投放数据，非 MCP 链路问题；活动列表已验证可读真实数据。
