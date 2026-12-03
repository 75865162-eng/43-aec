# Aec ERP — Java + MySQL 生产系统

> 本仓库是**唯一维护版本**：以 Aec/WMS 为标准，把原条条 ERP（Next.js/PostgreSQL）的能力完整迁移到 Java + MySQL 栈。
> 原 Next.js/PostgreSQL 老栈**不在本仓库**，且已不再维护。

## 技术栈

| 层 | 技术 |
|---|---|
| 前端 | `aec/aec-ui`（Vue 3 + Vite + Element Plus） |
| 网关 / 后端 | `aec/aec-gateway`、`aec-admin`、`aec-erp`、`aec-ai`（Java 11 / Spring Boot） |
| 基础设施 | MySQL 8 / Redis / Nacos（Docker Compose） |
| 数据 | MySQL 8 库：`db_admin`/`db_erp`/`db_amazon`/`db_amazon_adv`/`db_finance`/`db_quartz`/`db_quote`/`db_ai` |

- 登录账号：`admin@aecob.com` / `123456`
- 菜单口径：12 一级 / 39 二级 / 160 三级；超级管理员 `aec.admin-scope=all` 可见全部

## 目录

- `aec/`：全部 Java 后端模块 + Vue 前端 + 初始化 SQL（`aec/init-config/`）
- `deploy/aec-p0/`：单机生产部署（docker-compose、nginx、一键脚本）
- `docs/migration/`：迁移方案、P0-P4 落地报告、验收报告、运行栈澄清
- `scripts/page-acceptance.mjs`：Playwright 逐页验收工具
- `outputs/`：验收结果

## 从零部署（新机器）

环境要求：JDK 11、Docker + Compose、Node.js（仅前端构建用）。

```bash
# 0. 首次拉取必做：安装 2 个私有 jar 到本地 Maven 仓库（一次性，幂等）
#    ocean.client.java.biz.jar / aop-sdk-message-0.9.0.jar 随源码在
#    aec/aec-erp/erp-boot/src/main/resources/lib/，不在中央仓库。
#    不先执行会在 -am 编译时报 "Could not resolve com.biz:biz / alibaba.message"。
bash scripts/init-private-jars.sh /usr/lib/jvm/java-11-openjdk-amd64

# 1. 编译后端（JDK 11，离线或在线二选一）
cd aec
export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64
mvn -o -pl aec-gateway,aec-admin/admin-boot,aec-erp/erp-boot,aec-ai -am -DskipTests package

# 2. 构建前端
cd aec-ui && npm install && npm run build && cd ..
# 产物 aec-ui/dist 需拷到 deploy/aec-p0/html/

# 3. 拉起基础设施 + 4 个后端 + 前端
cd ..  # 回到仓库根
bash deploy/aec-p0/deploy.sh all

# 一键恢复（沙箱休眠/重启后）
bash deploy/aec-p0/restore.sh
```

## 验收

```bash
cd aec && bash verify-migration.sh all   # 编译 + 单测 + 冒烟
node scripts/page-acceptance.mjs             # 浏览器逐页验收菜单 href（仓库根目录执行）
```

运行栈与验收口径见 `docs/migration/RUNTIME-STACK-CLARIFICATION.md`；生产部署走 `docs/DEPLOY-方式A-团队部署说明.md`。

## 诚实边界

- 环境无真实 LLM / MCP / 卖家精灵 / 西柚 凭证：领域层接口与真实 HTTP client 已就位，但未用假数据冒充业务结果。
- `aec.admin-scope=all` 让超级管理员看到全部菜单（验收需要）；可用配置回退到原行为。
- 公网访问：临时隧道会轮换域名；固定域名需 Cloudflare Tunnel token，见 `deploy/aec-p0/CF-TUNNEL-SETUP.md`。
