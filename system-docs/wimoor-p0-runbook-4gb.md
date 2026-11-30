# Wimoor P0 地基跑通 Runbook（4GB 单机版）

> 基于三项已确认前提：**① 历史数据不要（数据从空库重来） ② 赛狐模块不要（迁移范围剔除） ③ 服务器 4GB 内存**。
> 目标：在 4GB 单机上把"精简版 Wimoor"完整跑起来——能登录、能看到菜单、清单内页面能打开——且**不碰现有生产**。这是全方案的验证地基，P0 不通过不进入后续阶段。

---

## 0. 三项前提对方案的影响（先看这个）

| 前提 | 带来的变化 | 对 P0 的影响 |
| --- | --- | --- |
| 历史数据不要 | 不写 PostgreSQL→MySQL 的 ETL/数据迁移；数据库从**空结构 + 系统基础数据**开始 | P0 大幅简化：只导表结构和 `t_user/t_role/t_sys_menu` 等系统表，无业务数据搬运 |
| 赛狐模块不要 | 迁移范围剔除赛狐（原估 112 个文件 + 相关 API）；条条 ERP 的赛狐功能不进 Wimoor | P0 无影响（赛狐本在 P2）；P2 工作量 −112 文件，工期缩短 |
| 机器 4GB | 相比原方案的 2GB，内存翻倍 | **关键结论：4GB 下不必做单体化改造**（原 2GB 方案要裁到 3 进程）。保留原生 Spring Cloud 架构即可，只需"去 Seata + JVM 小堆 + 轻量 DB/缓存"，改造量和风险显著下降 |

**一句话**：4GB 让我们可以用"原生架构 + 精简配置"跑通 P0，不用动 Java 代码结构，这是成本最低的路径。

---

## 1. 4GB 内存预算（实测配置下的估算）

原生 Wimoor 是 10 个 Spring Boot 服务 + Nacos + Seata + MySQL + Redis。经核对：**Seata 默认 `enabled=false`（全局事务代码仅 1 处）**，可完全不启。据此做减法：

### P0 最小集（只启地基必需服务）

| 组件 | 端口 | 关键配置 | 预估常驻内存 |
| --- | --- | --- | ---: |
| MySQL 8.0 | 3306 | `innodb_buffer_pool_size=384M` | ~450 MB |
| Redis 7 | 6379 | `maxmemory 96M` | ~25 MB |
| Nacos 2.x（单机/derby） | 8848 | `-Xms128m -Xmx256m` | ~350 MB |
| gateway | 8099 | `-Xms96m -Xmx160m` | ~220 MB |
| admin | 8100 | `-Xms128m -Xmx256m` | ~300 MB |
| erp | 8101 | `-Xms128m -Xmx256m` | ~320 MB |
| 系统 + page cache 余量 | — | — | ~400 MB |
| **P0 合计** | | | **~2.0 GB** |

留 **~2GB 余量**，P1/P2 再按需加 amazon(8102)、amazon-adv(8103)、finance(8106)、data(8104) 各 ~250–320MB，加满也约 3.3GB，仍在 4GB 内（需开 512MB swap 兜底）。

> JVM 统一加 `-XX:+UseSerialGC -XX:MaxMetaspaceSize=128m -Xss256k -XX:-UseContainerSupport`：小堆下 SerialGC 比 G1 省 100MB+/实例。

---

## 2. P0 范围界定

**做**
- Docker Compose 编排：MySQL / Redis / Nacos / gateway / admin / erp 六个容器
- 数据库：导入全部表结构 + `db_admin` 系统基础数据（用户/角色/菜单/字典），无业务数据
- Nacos：`standalone` 模式 + derby 内置库，导入 `init-config/nacos/DEFAULT_GROUP/*` 配置并把数据源指向容器服务名
- 后端：Maven 编译网关/admin/erp，去 Seata 依赖（默认已关，确认即可）
- 前端：Vite 构建 UI，代理指向网关 8099
- 验收：登录 → 菜单 → 清单内 ERP 页面可打开

**不做**（留后续阶段）
- 页面瘦身（P1）：P0 用全量 734 页验证，先证明"跑得起来"
- 条条 ERP 独有能力移植（P2/P3）：Lili/AI/选品/WMS 增强；赛狐已剔除
- 生产切换、域名、数据迁移：P0 全程在**本地/独立测试机**，零生产风险

---

## 3. 执行步骤

### Step 0 — 本机/测试机准备

需要一台 **4GB 内存**的 Linux（可以就是目标服务器，但**不要动现有 3000 端口的生产**；用不同端口和目录）。本机已具备：Java 20 / Maven 3.9 / Docker 27 / Compose v2.33。

> 注意：`pom.xml` 里 `<java.version>9</java.version>`，Java 20 编译会报 `Source option 9 is no longer supported`。P0 用 `-Djava.version=17` 覆盖，或装 JDK 17（`sdk install java 17.0.13-tem`）。运行镜像统一用 JRE 17。

```bash
mkdir -p /opt/wimoor-p0 && cd /opt/wimoor-p0
# 若用 JDK17
export JAVA_HOME=$(/root/.sdkman/bin/sdk home java 17.0.13-tem 2>/dev/null || echo $JAVA_HOME)
```

### Step 1 — 写 Docker Compose

`/opt/wimoor-p0/docker-compose.yml`（内网桥接，服务名即主机名）：

```yaml
version: "3.8"
services:
  mysql:
    image: mysql:8.0
    container_name: wm-mysql
    environment:
      MYSQL_ROOT_PASSWORD: "123456"
      MYSQL_DATABASE: db_admin
    command: --innodb-buffer-pool-size=384M --character-set-server=utf8mb4 --collation-server=utf8mb4_general_ci
    volumes:
      - ./mysql-data:/var/lib/mysql
      - ./init-sql:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost", "-p123456"]
      interval: 5s
      retries: 20

  redis:
    image: redis:7-alpine
    container_name: wm-redis
    command: redis-server --requirepass 123456 --maxmemory 96mb --maxmemory-policy allkeys-lru

  nacos:
    image: nacos/nacos-server:v2.2.3
    container_name: wm-nacos
    environment:
      MODE: standalone
      JVM_OPT: "-Xms128m -Xmx256m -XX:+UseSerialGC"
      SPRING_DATASOURCE_PLATFORM: mysql   # 用外部mysql存配置；若想更省内存可改 derby，见备注
      MYSQL_SERVICE_HOST: mysql
      MYSQL_SERVICE_DB_NAME: nacos_config
      MYSQL_SERVICE_USER: root
      MYSQL_SERVICE_PASSWORD: "123456"
    ports: ["8848:8848"]
    depends_on:
      mysql: { condition: service_healthy }
```

> 备注：Nacos 2.2 的 `standalone` 官方已不推荐内嵌 derby，稳妥起见用外部 MySQL 建 `nacos_config` 库（脚本在 Nacos 发行包 `conf/mysql-schema.sql`）。这部分内存已计入。

后端服务（admin/erp/gateway）**先不写在 compose 里**，Step 4 编译好 jar 后再以同样方式加入（避免编译前反复拉起失败）。

### Step 2 — 初始化数据库（空结构 + 系统数据）

Wimoor 仓库自带全部 SQL：`/workspace/wimoor/init-config/mysql/`。

```bash
cd /workspace/wimoor
# 2.1 建库（Nacos 配置库 + 业务库）
docker exec -i wm-mysql mysql -p123456 <<'SQL'
CREATE DATABASE IF NOT EXISTS nacos_config DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS db_admin DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS db_amazon DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS db_amazon_adv DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS db_erp DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS db_finance DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS db_quartz DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS db_quote DEFAULT CHARSET utf8mb4;
SQL

# 2.2 导表结构（所有库）
for db in db_admin db_amazon db_amazon_adv db_erp db_finance db_quartz db_quote; do
  for f in init-config/mysql/数据库结构/$db/*.sql; do
    docker exec -i wm-mysql mysql -p123456 $db < "$f"
  done
done

# 2.3 只导 db_admin 系统基础数据（用户/角色/菜单/字典），不导任何业务数据
for f in init-config/mysql/数据/db_admin/{t_user,t_role,t_sys_menu,t_sys_role_menu,t_role_menu,t_user_role,t_sys_permission,t_sys_dict,t_sys_dict_item,t_shop,t_user_shop}.sql; do
  docker exec -i wm-mysql mysql -p123456 db_admin < "$f"
done
```

默认管理员账号在 `t_user.sql` 中（`admin@wimoor.com`），密码为 Wimoor 标准加密串，见该文件；P0 验收用此账号登录。

> **"历史数据不要"落点**：上面 2.3 只导系统表，2.2 的结构是空表。条条 ERP 的 PostgreSQL 业务数据一律不迁。这正是本前提的兑现。

### Step 3 — 配置 Nacos

等 Nacos healthy 后，导入配置并改数据源指向容器服务名：

```bash
# 3.1 导入配置（用 Nacos OpenAPI）
for f in /workspace/wimoor/init-config/nacos/DEFAULT_GROUP/wimoor-*; do
  dataid=$(basename "$f")
  curl -X POST "http://127.0.0.1:8848/nacos/v1/cs/configs" \
    --data-urlencode "dataId=$dataid" --data-urlencode "group=DEFAULT_GROUP" \
    --data-urlencode "content@$f"
done

# 3.2 关键修改：wimoor-common 里 mysql.host / redis.host 从 localhost 改为服务名
curl -X POST "http://127.0.0.1:8848/nacos/v1/cs/configs" \
  --data-urlencode "dataId=wimoor-common" --data-urlencode "group=DEFAULT_GROUP" \
  --data-urlencode "content=$(cat /workspace/wimoor/init-config/nacos/DEFAULT_GROUP/wimoor-common | sed 's/mysql.host=localhost/mysql.host=mysql/; s/redis.host=127.0.0.1/redis.host=redis/')"
```

确认 `wimoor-commom-ext` 中 `seata.enabled=false`（已默认关闭，无需改）。

### Step 4 — 编译后端（gateway / admin / erp）

```bash
cd /workspace/wimoor
mvn -pl wimoor-gateway,wimoor-admin/admin-boot,wimoor-erp/erp-boot -am \
  clean package -DskipTests -Djava.version=17
```

产物：
- `wimoor-gateway/target/*.jar`
- `wimoor-admin/admin-boot/target/*.jar`
- `wimoor-erp/erp-boot/target/*.jar`

为每个 jar 建轻量启动镜像（`Dockerfile.jre17`，放在各 target 目录）：

```dockerfile
FROM eclipse-temurin:17-jre
COPY *.jar /app.jar
ENV JAVA_OPTS="-Xms128m -Xmx256m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m -Xss256k"
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar /app.jar"]
```

把它们加入 compose（端口沿用原生配置：gateway 8099 / admin 8100 / erp 8101），`NACOS_SERVER_ADDR=nacos:8848`、`NACOS_IP` 设容器名，依赖 nacos healthy。

### Step 5 — 构建前端 UI

```bash
cd /workspace/wimoor/wimoor-ui
pnpm install   # 或 npm install
pnpm build     # 产物 dist/
```

`vite.config.js` 中 `serverurl='http://localhost:8099'` 是**开发代理**；生产构建后由 nginx 把 `/api`、`/admin/api`、`/erp/api` 等前缀反代到网关 8099。P0 起一个 nginx 容器挂载 `dist/`，配好反代即可。

### Step 6 — 启动并验收

```bash
docker compose up -d
docker compose ps          # 六个容器全部 Up/healthy
docker stats --no-stream   # 看实际内存，确认总量 < 3GB
```

**验收清单（全过才算 P0 通过）**
- [ ] MySQL / Redis / Nacos / gateway / admin / erp 六个容器 healthy
- [ ] `docker stats` 内存合计 < 3GB，未吃 swap
- [ ] 浏览器访问前端登录页正常渲染
- [ ] 用 `admin@wimoor.com` 能登录（验证码/SMS 若需外部服务，P0 先临时关闭或打桩）
- [ ] 登录后菜单树加载出 12 个一级菜单（对照清单）
- [ ] 点开清单内若干 ERP 页面（如产品管理、品牌管理）不 404 / 不 500
- [ ] 网关日志无 Feign 调用失败（未启的服务对应页面暂时打不开属预期，记录在案）

---

## 4. 回滚与风险控制

- **零生产影响**：P0 全程在独立目录 `/opt/wimoor-p0` + 独立端口，现有 3000 端口生产不动。验证失败直接 `docker compose down -v`，删除目录即可，无残留。
- **编译失败**：优先用 JDK 17 覆盖 `-Djava.version=17`；若 Spring Cloud 2021 与 JDK17 有兼容问题，退到 JDK 11。
- **内存超预算**：先砍 admin（P0 登录可临时用 erp 自带 auth？需验证）；或把 Nacos 换 derby 省 ~100MB；最后手段开 512MB swap。
- **登录验证码**：Wimoor 短信/邮箱验证码依赖外部配置，P0 在 Nacos 配置里临时关闭或直连测试账号，避免卡在登录。

---

## 5. P0 通过后衔接

| 阶段 | 内容 | 4GB 下动作 |
| --- | --- | --- |
| P1 | 页面瘦身 734→126 + 菜单裁剪 | 归档 608 页，内存略降；加 amazon/amazon-adv/finance 服务验证 160 菜单全通 |
| P2 | 条条 ERP 独有能力移植（**已剔除赛狐**） | WMS 增强 / Lili / 选品 / AI 对话按增量模块迁入 |
| P5 | 生产切换 | 待 P0–P4 全部验收后再切，本 runbook 不涉及 |

---

## 6. 需要你拍板的两点（影响 P0 能否一次通过）

1. **P0 在哪台机器跑**：就在目标 4GB 服务器（与现有生产共存，端口隔离），还是另开一台临时 4GB 测试机？共存更省事但要小心端口/内存互相挤占。
2. **登录验证码**：P0 是否允许我临时关闭短信/邮箱验证码、用固定测试账号登录？还是必须保留真实验证码链路？

确认这两点后，我可以直接按 Step 0–6 在 4GB 机器上执行 P0，全程不动生产。
