# 13 — Java 公共模块重构方案

> 性质：架构分析 + 分阶段重构方案（**未实施重构**）。
> 事实来源：云电脑源码静态分析。

---

## 1. 现有公共模块结构

`aec-common` 下有 9 个公共子模块：

| 模块 | 职责（包路径） |
|---|---|
| common-core | 通用结果/常量（com.aec.common.result） |
| common-core-ext | 核心扩展 |
| common-entity | 公共 POJO（com.aec.common.pojo） |
| common-mvc | MVC 配置（com.aec.common.mvc，含 WebMvcConfig / Feign 配置） |
| common-mybatis | MyBatis-Plus + 数据源 + 代码生成器 + UUIDUtil |
| common-redis | Redis 封装（com.aec.common.redis） |
| common-storage | 存储 POJO（com.aec.common.pojo） |
| common-swagger | Swagger/SpringDoc 配置（com.aec.swagger.config） |

## 2. 公共能力分布（任务书要求梳理）

| 能力 | 现状 | 重复情况 |
|---|---|---|
| 登录认证 | admin-boot（Shiro/CAS，P3 重写中） | 单模块，暂不抽 |
| 权限管理 | admin-boot | 单模块 |
| Amazon API 公共调用 | amazon-boot / amazon-sp-api / amazon-adv 各自封装 | **可能重复，待分析** |
| HTTP 客户端 | 16 个 pom 引入 httpclient/okhttp/feign | 依赖分散，实现可能重复 |
| JSON 处理 | fastjson2 兼容层（6 模块） | 已统一版本 |
| 文件/图片/Excel | 各模块散落 | 待分析 |
| 异常处理/日志 | common-core + 各模块 | 部分公共 |
| 参数校验 | javax→jakarta.validation 已迁移 | 注解统一 |
| 缓存 | common-redis | 已公共 |
| 公共 DTO/工具类 | common-entity + 各模块 Util | UUIDUtil 6 处重复（见 12 文档） |

## 3. 模块依赖原则

- 当前依赖：业务模块 → common-*；common 内部有层级（core ← mvc/mybatis/redis）。
- 需检查是否存在循环依赖（common 之间、业务模块之间）。

## 4. 分阶段重构方案（按业务边界，不一次性塞进公共模块）

### 阶段 1（低风险，本轮可做）
- **UUIDUtil 统一**：确认 common-mybatis 的公共实现与其余 5 处一致后，逐步替换。每次一个模块 + 编译。
- **校验注解统一**：jakarta.validation 迁移已完成（P3 WIP），保持。

### 阶段 2（中风险，需专项）
- **HTTP 客户端收敛**：抽出统一 RestTemplate/WebClient 封装到 common-core-ext，替换分散的 httpclient/okhttp 调用。需逐个验证超时/重试/代理配置。
- **Excel 工具统一**：抽公共 ExcelUtil（基于 POI），替换各模块重复实现。

### 阶段 3（高风险，独立立项）
- **Amazon API 公共层**：分析 amazon-boot / amazon-sp-api / amazon-adv 的 SP-API 调用，抽公共 client + 鉴权（refresh token 三件套），统一重试/限流/分页。
- **认证公共化**：P3 完成 Spring Security 重写后，评估是否抽公共 security starter。

## 5. 兼容性方案
- 保留旧接口作为兼容层（@Deprecated），新公共接口并行。
- 逐步迁移调用方，全部迁移后再移除旧实现。
- 不改数据库结构与前端契约。

## 6. 交付
- 现有模块依赖图（本文描述）
- 公共模块规划（上文）
- 分阶段迁移方案（上文）
- 兼容性方案（上文）

## 7. 验收状态
- 公共模块盘点：完成
- 重复能力识别：完成
- 重构实施：**未执行**（属架构级改动，需独立立项 + 全量回归）

**当前状态：方案完成（C），未实施重构。**
