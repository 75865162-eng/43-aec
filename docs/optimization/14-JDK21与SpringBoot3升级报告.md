# 14 — JDK 21 + Spring Boot 3.x 升级报告

> 性质：架构级升级（源码层编译/测试/前端构建已全绿，端到端回归待测试环境）。用户决策：保持当前 main 继续修；Shiro→Spring Security 重写并接受无法端到端验证。
> 版本矩阵来自 Maven 官方/镜像实际查证，非猜测。

---

## 1. 版本矩阵（已锁定并查证）

| 组件 | 原基线（任务书描述） | 首轮升级 494bb53d | 当前 WIP ae854aaf |
|---|---|---|---|
| JDK | 11 | 17 | **21** |
| Spring Boot | 2.6.13 | 2.7.18 | **3.3.9** |
| Spring Cloud | 2021.0.5 | 2021.0.9 | **2023.0.5** |
| Spring Cloud Alibaba | 2021.0.5.0 | 2021.0.6.2 | **2023.0.3.3** |
| MyBatis-Plus | 多版本 | 3.4.3 | **boot3 starter 3.5.7** |
| fastjson | 1.2.28 | 2.0.57 兼容层 | 2.0.57 兼容层 |
| Druid | 1.2.4 | 1.2.23 | 1.2.23（jakarta 类路径） |
| Lombok | 1.18.18 | 1.18.34 | 1.18.34 |
| seata | io.seata | io.seata | org.apache.seata（BOM 管理） |

### 版本查证记录
- Boot 3.3.9 / Cloud 2023.0.5 / Alibaba 2023.0.3.3：Maven 中央仓库确认存在。
- MyBatis-Plus `mybatis-plus-spring-boot3-starter` 3.5.7：确认存在。
- jackson-core：原写的 2.19.4 **不存在**，纠偏为 2.17.3（Boot 3.3.9 BOM 管理版本）。
- druid-spring-boot-3-starter 1.2.23：确认存在。
- spring-security-cas 6.3.7 + apereo cas-client-core 4.0.4：确认可达。

## 2. javax → jakarta 迁移（已完成）

- **1793 文件、2390 处**精确替换，4 类前缀零残留：
  - `javax.servlet` → `jakarta.servlet`（165）
  - `javax.persistence` → `jakarta.persistence`（568）
  - `javax.validation` → `jakarta.validation`（92）
  - `javax.annotation` → `jakarta.annotation`（263）
- **未改** JDK 标准库命名空间：`javax.xml`/`javax.crypto`/`javax.imageio`/`javax.sql`/`javax.net`/`javax.mail`（229 处）。Code.java 的 `javax.imageio` 正确保留。
- 坐标迁移：mysql-connector-java→mysql-connector-j、javax.validation:validation-api→jakarta.validation-api、javax.annotation-api→jakarta.annotation-api、seata groupId io→org.apache。

## 3. Boot3 API 适配（已完成的编译修复）

| 问题 | 修法 | 依据 |
|---|---|---|
| MysqlGenerator 3.3.x 生成器 API 失效 | 按 3.5.7 builder API 重写（javap 反查确认） | javap |
| WebMvcConfigurerAdapter 移除 | 改 implements WebMvcConfigurer | Spring 6 删除该适配器 |
| Druid StatViewServlet/WebStatFilter 用 javax | import 改 `com.alibaba.druid.support.jakarta.*`（druid 1.2.23 同 jar 内含 jakarta 版，javap 确认） | javap |
| setReadTimeout 移除（Spring6/HttpClient5） | 用 HttpClient5 RequestConfig.setResponseTimeout 保留 60s 语义 | javap |
| `ServerHttpRequest.getMethodValue()` 移除（Spring6 WebFlux） | gateway SecurityGlobalFilter 改 `getMethod().name()` | clean 编译暴露 |
| Boot3/OpenFeign4 不再传递 `spring-boot-starter-aop` | aec-data 显式补 `spring-boot-starter-aop`（DataSourceAspect 依赖 aspectjweaver，原始 Boot2.7 靠 openfeign 间接传递） | 原始版本 worktree 对比验证 |
| log4j 1.2.17 高危 CVE | 移除（源码 0 引用） | 源码扫描 |
| Seata 版本冲突 | 交 Alibaba BOM 管理，删父 pom 显式版本 | BOM 分析 |
| ehcache/httpclient Boot3 不再管理 | 父 pom 补 dependencyManagement（沿用 Boot2.7 版本） | BOM 对比 |

## 4. 分阶段执行（任务书 P3 阶段 A–H）

| 阶段 | 内容 | 状态 |
|---|---|---|
| A | JDK21 编译兼容性 | 已完成 |
| B | Spring Boot 3.x | 已完成（pom 3.3.9） |
| C | Spring Cloud + Alibaba | 已完成（2023.0.5 / 2023.0.3.3） |
| D | javax→jakarta | 已完成（2390 处） |
| E | ORM/日志/JSON/安全组件 | 已完成（MyBatis-Plus/fastjson2/log4j/Shiro→Spring Security 重写编译通过） |
| F | 第三方 SDK（Amazon/阿里私有） | 保留，编译通过（运行时待测试环境） |
| G | 全模块编译 | **已达成（全模块）**：补齐 com.aec.common.core 源码包后，31 模块 clean compile + test 全绿，无排除模块 |
| H | 测试环境接口/业务/性能回归 | 未开始（云电脑无业务数据） |

## 5. Shiro → Spring Security 6 重写（最高风险，进行中）

### 认证机制分析（已确认）
- 全项目 **0 处** `@RequiresPermissions`/`@RequiresRoles` 注解——Shiro 是"薄壳"。
- `MyRedisSessionDao` 已写但 `securityManager.setSessionManager()` 被注释（ShiroConfig 第174行）——**Redis Session 实际未启用**。
- `CasUserRealm.doGetAuthenticationInfo()` 是纯 `super` 空实现。
- 真正登录态走 `LoginController.setSession()` 自管 Redis token（jsessionid）。
- Shiro 仅承载 CAS SSO 回调（`/shiro-cas`）、验证码过滤器、登出。

### 重写范围
- admin-boot 16 个认证文件（ShiroConfig / CasUserRealm / MyCasFilter / GetCodeFilter / SystemLogoutFilter / SystemUserFilter / MyRedisSessionDao / BootShiroRedisConfiguration 等）。
- CAS 客户端：jasig（javax）→ apereo java-cas-client（jakarta）或 spring-security-cas 6.3.7。
- 保留：CAS 单点登录、验证码、登出、免密登录、LoginController Redis token 登录态。

### 风险
- 认证链路重写后必须完整回归：登录/CAS回调/登出/权限/Redis会话。
- 生产当前 JDK11，部署此版本必须先升 JDK21（远端脚本已切 JDK17，仍不匹配）。

## 6. 验收标准（任务书 3.4）

| 标准 | 状态 |
|---|---|
| 全部模块编译成功 | **达成**（补齐 com.aec.common.core 后 31 模块 clean compile 全绿，0 错误，无排除模块） |
| 私有 JAR 正常加载 | 编译期加载通过（运行时待测试环境） |
| 前端构建成功 | **达成**（pnpm install --frozen-lockfile + build，需 NODE_OPTIONS=--max-old-space-size=8192） |
| 自动化测试通过 | **达成**（aec-ai 173 项 + erp 33 项，0 失败 0 错误） |
| 登录认证/权限控制正常 | 重写编译通过，**端到端待回归**（CAS/验证码/登出/Redis 会话） |
| DB/Redis/Nacos 正常 | 待测试环境 |
| Amazon API 正常 | 待测试环境 |
| 无明显性能退化 | 待压测 |

### 编译验证实测（2026-12-03，最终）
```
mvn clean compile -DskipTests -fae          → BUILD SUCCESS，31 模块 SUCCESS，0 错误
mvn test -fae                               → BUILD SUCCESS，aec-ai 173 + erp 33 测试全通过
pnpm install --frozen-lockfile              → EXIT 0
NODE_OPTIONS=--max-old-space-size=8192 pnpm build → EXIT 0（1m30s）
```

### com.aec.common.core 缺失根因与补齐（本轮完成）
- **真正根因**：根 `.gitignore` 第 4 行的 `core` 规则（本意忽略 core dump）误伤了源码目录 `com/aec/common/core/`，导致 finance/gen 引用的 14 个 RuoYi 标准类**从未入库**——这才是"原始既有缺失"的根因（非业务伪造、非 jar 缺失）。
- **补齐方式**：从 RuoYi 官方仓库（Gitee `y_project/RuoYi` v4.7.9）获取真实源码，按 AEC 包结构归并 + Boot3(jakarta) 适配；编译驱动逐轮补齐 32 个类（14 业务直接引用 + 18 传递依赖）。
- **裁剪原则**：业务 0 处使用的敏感路径裁剪——ShiroUtils/XssValidator/SysDept/SysRole/RuoYiConfig Spring 绑定等均未引入（避免与 Spring Security 重写冲突）；DictUtils/FileUtils/ImageUtils/FileTypeUtils 精简为保留业务所需 API 的真实实现（非空壳）。
- **AEC 扩展**：Result 补 getData/getMessage/failed/getOrDefault；BaseController 补 toResult 别名；Excel 补 alias 属性；GenConstants 补 3 个 HTML 控件常量；TreeEntity 补 children/hasChildren。
- **.gitignore 修复**：加例外规则 `!aec/aec-common/common-core-ext/src/main/java/com/aec/common/core/**`，保留 core dump 忽略。

**结论**：架构迁移源码层编译/测试/前端构建**全模块全绿（31 模块，无排除）**，**但认证链路端到端、业务回归、性能压测均待测试环境**。按任务书"达不到完整验收标准，保留原版，不得强行合并"——**不得部署生产**。

## 7. 生产前置条件（红色警告）
- `java.version=21`，生产运行服务当前 JDK11（远端部署脚本已切 JDK17）。
- 要部署此架构级版本，生产必须：升 JDK21 → 全量编译 → 测试环境全量回归 → 分批灰度。
- 未经批准不得在生产执行。
