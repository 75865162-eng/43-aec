# Wimoor ERP 系统完全操作手册（从零开始，逐页读懂）

> 面向对象：完全没接触过这套系统的人。目标：**读完这本，你能自己登录、逐页操作、并且听懂别人说的每一句技术术语。**
> 配套文档：《名词在系统里怎么用 + 对话逐句翻译》。
> 版本：2026-11-26　对应代码：GitHub `75865162-eng/TT` 的 `java-only` 分支。

---

## 目录（先知道全貌，再逐章深入）

| 章 | 讲什么 | 读完你能 |
|---|---|---|
| 第 0 章 | 这本书怎么读 | 知道用哪章解决哪个问题 |
| 第 1 章 | 这套系统到底是什么、从哪来的 | 讲清楚"两套系统合并"这件事 |
| 第 2 章 | 第一次怎么把系统打开、登录 | 从零看到登录页并进去 |
| 第 3 章 | 认识界面上的每一个部件 | 知道左边菜单、上面搜索框、列表按钮都是干嘛的 |
| 第 4 章 | 点一下鼠标，背后跑完一整圈 | 听懂"nginx / gateway / Nacos / 服务 / 数据库"怎么配合 |
| 第 5 章 | 十大模块逐页怎么操作 | 对着菜单，一个页面一个页面会用 |
| 第 6 章 | 条条搬过来的 AI 功能怎么用 | 用 AI 问答、技能中心、选品研究等 |
| 第 7 章 | 数据存在哪、菜单从哪来 | 搞懂 MySQL、菜单表、为什么页面会"删了又冒出来" |
| 第 8 章 | 出问题怎么看、怎么修 | 遇到 502/503/白屏/跳登录不慌 |
| 第 9 章 | 一句话记住 + 名词速查 | 能用一句话讲给朋友听 |

---

## 第 0 章　这本书怎么读

这不是一本"背概念"的书，是一本**对着屏幕操作**的书。读法建议：

1. 先按第 2 章把系统跑起来、登录进去；
2. 对着左侧菜单，翻到第 5 章找到对应模块，一边看一边点；
3. 遇到听不懂的词（比如"网关""会话""幂等"），翻到配套的《名词》文档，那里有**中英文、音标、原义、在系统里的位置、形象记忆**五样东西；
4. 遇到报错，翻第 8 章排查表。

**贯穿全书的一句话**（现在不用懂，读完就懂）：

> 用户在**浏览器**（browser）里点一下 → 请求经过**门面 nginx** → **总机 gateway** 查**通讯录 Nacos** → 转给对应的**微服务**（一个个 jar 小程序）→ 微服务读写**数据库 MySQL** → 数据原路返回，页面显示出来。

---

## 第 1 章　这套系统到底是什么、从哪来的

### 1.1 一句话认识它

它是一个**亚马逊卖家的 ERP 管理系统**（ERP = Enterprise Resource Planning，企业资源计划，读作 /ˈɜːprɪpraɪz/ "资源计划"）。卖家卖货要管的全部环节——商品、订单、仓库、采购、发货、广告、账目、财务——它都管，再加一个 AI 助手帮着选品和分析。

### 1.2 为什么会有"两套系统"这件事（我们对话里反复出现的背景）

最开始这里同时存在两套程序：

| | 条条 ERP（老/新写的） | Wimoor / WMS（成熟的开源系统） |
|---|---|---|
| 技术 | Next.js（前端框架）+ PostgreSQL（数据库） | Java（后端语言）+ MySQL（数据库） |
| 角色 | 我们想迁移的功能来源 | 决定保留下来的"标准" |
| 现状 | **退役归档，不再维护** | **唯一的正式系统** |

我们做的关键决定（你对话里说过的原话意思）：

> **"以真正的 Wimoor 为标准，以后我就只维护 Wimoor，把条条的内容迁进来；历史数据不要，赛狐不要，卖家精灵和西柚保留。"**

所以现在这套系统的完整定义是：

> **Wimoor 的骨架（Java + MySQL）+ 条条的独有能力（AI 对话、技能中心、选品研究、销量统计），合成一套，只维护这一套。**

这句话里每个词的落点，后面都会讲到：
- "骨架"= Wimoor 原有的 10 大模块、菜单、数据库表结构；
- "条条的独有能力"= 全部并进了 `ai` 这个服务（第 6 章详讲）；
- "只维护一套"= 代码只推到 GitHub 的 `java-only`（纯 Java）分支，Next.js 那套不推。

### 1.3 系统由哪些"部件"组成（记住"一家公司"的比喻）

把系统想成一家公司，每个部件是一个岗位。这张表是全书的地基，后面所有操作都会回到它：

| 岗位比喻 | 程序里的名字 | 中文/音标 | 它到底干什么 |
|---|---|---|---|
| 公司大门 + 接待员 | **nginx** | 恩吉克斯 /ˈɛndʒɪŋks/ | 把你输入的网址变成网页显示出来；把你的请求往里转 |
| 总机接线员 | **gateway** | 网关 /ˈɡeɪtweɪ/ | 看你请求哪个功能，转给对应的部门 |
| 公司通讯录 | **Nacos** | 那扣斯 /nɑːˈkoʊs/ | 记录"每个部门现在在哪台机器上运行、还活着吗" |
| 人事部 | **admin 服务** | 管理员 | 登录、账号、角色、**菜单**都归它管 |
| 仓库采购部 | **erp 服务** | — | 商品、采购、仓库、出入库、库存 |
| 亚马逊专员 | **amazon 服务** | — | 店铺授权、订单、广告、FBA 报表 |
| 财务部 | **finance 服务** | — | 利润、成本、账目、结算 |
| 智囊团 | **ai 服务** | — | AI 对话、技能中心、选品研究、销量统计 |
| 其他专项部门 | data / quote / gen / amazon-adv | 数据/报价/代码生成/广告 | 各自专项功能 |
| 档案室（大账本） | **MySQL** | 我的sequel /ˌmaɪ ˈsiːkwəl/ | 所有数据真正存放的地方 |
| 前台便签本 | **Redis** | 瑞迪斯 /ˈrɛdɪs/ | 临时记"谁登录了"、常用数据，快但断电即丢 |

这些"部门"在程序里叫**微服务**（microservice /ˈmaɪkroʊsɜːrvɪs/：micro 小 + service 服务），每一个都是一个能独立运行的小程序，文件后缀是 **jar**（/dʒɑːr/，Java ARchive 的缩写，"爪哇压缩包"）。系统一共起了 **10 个**这样的 jar。

---

## 第 2 章　第一次怎么把系统打开、登录

### 2.1 先理解一个特殊环境：沙箱会"重置"

我们这套系统跑在一个叫**沙箱**（sandbox /ˈsændbɑːks/，" sandbox 沙盒"，隔离的临时运行环境）的地方。它有两个你必须知道的特点：

1. **它会定期回收重启**：大约每 20～30 分钟，环境会把后台跑的程序和数据库容器全部关掉重来。所以我之前说"任务总失败"——**不是磁盘空间不够**（实测磁盘 256G 剩 237G、内存 123G 剩 101G，非常充足），而是**程序被重启冲掉了**。
2. **重启后要"喊大家回来上班"**：这就是 `start-all.sh` 这个脚本的作用。

> `start-all.sh` 直译"全部启动脚本"。它一条命令把数据库、缓存、注册中心和 10 个后端服务全部拉起来。你只要记住：**打不开系统，先跑它。**

```bash
# 在 /workspace/woker/deploy/wimoor-p0 目录下
bash start-all.sh
```

### 2.2 打开网址，看到登录页

系统启动后，在浏览器地址栏输入：

```
http://127.0.0.1:8080/
```

这里每个部分的意思（对应第 4 章会展开）：

- `http://`：传输协议，网页怎么传（HTTP = HyperText Transfer Protocol 超文本传输协议）。
- `127.0.0.1`：叫**回环地址**（loopback），意思是"我自己这台机器"，也就是沙箱本机。
- `8080`：**端口**（port /pɔːrt/，原义"港口"），nginx 这个门面在 8080 号"港口"接收你的访问。

看到登录页，说明**前端（frontend，前台界面）**正常。前端就是用 Vue（/vjuː/，法语"视图"）写出来的网页界面，由 Vite（/viːt/，法语"快"）这个构建工具打包。

### 2.3 登录：输入账号密码后发生了什么

账号密码：

```
账号：admin@wimoor.com
密码：123456
```

点"登录"这一下，系统内部跑了这几步（这就是我之前说的"发工作证"）：

1. 你的账号密码被打包成一个**请求**（request），发向 `admin` 服务（人事部）。
2. admin 服务去 **MySQL** 的账号表里核对：这个账号存在吗？密码对吗？
3. 核对通过，admin 生成一张**会话**（session /ˈsɛʃən/，词根 sess = sit 坐，"你登录后在系统里坐一会儿的这段时间"），也叫 **token**（令牌 /ˈtoʊkən/，"代币、信物"，证明你是你的工作证）。
4. 这张工作证会被记在 **Redis**（前台便签本）里，同时发一份给你的浏览器存着（存在 **localStorage**，即"浏览器本地小仓库"）。
5. 之后你每点一个页面、每发一个请求，浏览器都会自动带上这张工作证。系统一看："哦，是 admin，通过。"

> **为什么验收时会"跳回登录页"？** 因为工作证有有效期，叫 **session TTL**（TTL = Time To Live，"存活时间"）。过期了系统就不认你了，得重新登录。之前的自动验收脚本（page-acceptance.mjs）专门写了"会话自愈重登"（session self-healing）——发现跳登录页就自动重新登录再继续测。这不是系统坏了，是正常工作证过期。

### 2.4 登录后看到主界面

进去之后你会看到：

- **左侧**：一棵菜单树（一级 → 二级 → 三级），可以展开收起；
- **顶部**：当前位置、用户信息、退出按钮；
- **右侧主区域**：你点开的页面内容。

左侧菜单**不是写死在网页里的**，而是登录时 admin 服务从 MySQL 的 `t_sys_menu`（系统菜单表）读出来、拼成树返回的。这正是"删掉的页面又冒出来"那件事的关键，第 7 章专门讲。

---

## 第 3 章　认识界面上的每一个部件

在点具体功能前，先把"通用零件"认全。几乎每个列表页都长一个样，认一次会一片。

### 3.1 左侧菜单树

```
▼ 产品                      ← 一级菜单（大分类）
   ▼ 基础产品                ← 二级菜单（子分类）
      · 产品管理             ← 三级菜单（真正能点开的页面）
      · 标签管理
```

- 一级、二级通常只是**分组**（href 是"—"，点了只是展开），真正能打开页面的是**三级**。
- 菜单的层级靠一个字段 `parent_id`（父编号）连起来：子菜单的 `parent_id` 指向父菜单的 `id`，一串起来就成了树。
- 菜单能显示多少个，取决于 `visible`（可见开关）：`visible=1` 显示，`visible=0` 隐藏。

### 3.2 列表页的通用按钮（增删改查 CRUD）

CRUD（读作 /krʌd/，Create/Read/Update/Delete 首字母，增删改查）是后台管理系统的基本动作，几乎每页都有：

| 按钮 | 作用 | 对应英文/名词 |
|---|---|---|
| 查询 / 搜索 | 按条件筛出数据 | query（/ˈkwɪəri/，"提问"） |
| 新增 | 建一条新记录 | create |
| 编辑 | 改一条记录 | update |
| 删除 | 删一条记录 | delete |
| 导出 | 把表格下成 Excel | export |
| 重置 | 清空查询条件 | reset |
| 分页 | 上一页/下一页/第几页 | pagination |

### 3.3 表格、弹窗、表单

- **表格**（table）：数据显示成一个个格子，对应数据库里的一张表。
- **弹窗**（modal / dialog）：点"新增"弹出的小窗口，填完点确定提交。
- **表单**（form）：弹窗里让你填的字段（名称、日期、数量……）。

> 名词串讲：你在页面点"查询"，本质是这个网页（前端）发了一条带条件的 **API 请求**（API = Application Programming Interface，应用程序接口，两个程序说话的窗口）给后端，后端去 MySQL 用 **SQL**（Structured Query Language，结构化查询语言，读 /ˈsiːkwəl/）**query**（查询）出数据，再返回给页面画成表格。

---

## 第 4 章　点一下鼠标，背后跑完一整圈（核心流程）

这一章是全书最重要的部分。把"点开仓库列表"这一件事拆成慢动作，你会听懂所有技术词。

### 4.1 完整旅程（9 步）

假设你在左侧菜单点了"仓库 → 基础信息 → 仓库列表"：

```
① 你的鼠标点击（浏览器 browser）
        ↓  浏览器发出一个 HTTP 请求：/erp/warehouse/base 的数据接口
② 公网隧道（tunnel）→ nginx（门面，8080 端口）
        ↓  nginx 看路径：/api/ 开头的转给后端，其他的是网页文件
③ nginx 先把网页文件（HTML/JS/CSS）给你 → 你看到界面骨架
        ↓  界面上"仓库列表"要数据，前端发请求 /api/erp/.../list
④ nginx 把请求转发（reverse proxy 反向代理）给 gateway（总机）
        ↓
⑤ gateway 查 Nacos（通讯录）：erp 服务现在在哪台机器、活着吗？
        ↓  找到地址
⑥ gateway 把请求转发给 erp 服务（那个 warehouse 部门）
        ↓
⑦ erp 服务执行代码，去 MySQL 查仓库表（SELECT ... FROM ...）
        ↓  数据库返回数据行
⑧ erp 把数据整理成 JSON 格式，原路返回给 gateway → nginx → 浏览器
        ↓
⑨ 浏览器（Vue 页面）把数据显示成表格 → 你看到了仓库列表
```

### 4.2 每一步里的名词，逐个讲透

**① 浏览器 browser**（/ˈbraʊzər/，"浏览的人"）：你用的 Chrome/Edge 这类软件。它负责显示网页和发出请求。

**② 公网隧道 tunnel**（/ˈtʌnəl/，原义"隧道"）：系统跑在沙箱内部，外网访问不到。隧道就是"从公网钻进沙箱的一条专用通道"。之前用的 lhr 链接就是临时隧道，重启会变；要走固定域名，用你的腾讯云域名 + Cloudflare Tunnel（Cloudflare 是 CDN/安全公司，Tunnel 是它的内网穿透工具）。

**nginx**（恩吉克斯）：公司大门。它做两件事：
- **serve 静态文件**：把 Vue 打包好的网页文件发给浏览器；
- **反向代理 reverse proxy**（/rɪˈvɜːrs ˈprɑːksi/，"反着帮你去取"）：把 `/api/...` 的请求转给后面的 gateway。

> 这里有个之前修过的坑：一开始 nginx 没配 `/api/` 转发规则，前端发的 `/api/xxx` 请求被当成网页路径，返回了首页 HTML（而不是 JSON 数据），页面就白屏/报错。后来加了这条规则才对：
> ```nginx
> location /api/ {
>     rewrite ^/api/(.*)$ /$1 break;   # 去掉 /api 前缀
>     proxy_pass http://127.0.0.1:8099; # 转给后端网关
> }
> ```

**③ gateway 网关**（/ˈɡeɪtweɪ/，gate 门 + way 路，"进大门的那条路"）：所有后端请求的统一入口。它自己不干业务，只看路径该转给谁。这个"按路径转给不同服务"的动作叫**路由 route**（/ruːt/，"路线"）。比如 `/admin/...` 转给 admin 服务，`/erp/...` 转给 erp 服务。

**⑤ Nacos 注册中心**（那扣斯）：微服务启动时会"到 Nacos 报到"（叫**注册**），告诉它"我叫 erp，我的地址是 10.0.0.5:8102"。gateway 要找 erp 时就去 Nacos 查。如果某个服务没启动/没报到，gateway 就找不到它 —— 报错就是之前看到的 **"Load balancer does not contain an instance for the service wimoor-amazon"**（负载均衡器里找不到这个服务的实例）。这就是广告服务启动错误的根因：广告服务（wimoor-amazon / wimoor-amazon-adv / wimoor-quote）压根没起来，所以 Nacos 通讯录里没它们。

> **负载均衡 load balance**（/loʊd ˈbæləns/，"分担重量"）：同一个服务可能有多个实例，把请求分摊给它们，避免一个累死。Nacos 配合网关做这件事。

**⑦ 微服务 + MySQL**：erp 服务是一段 Java 程序，跑在 **JVM**（Java Virtual Machine，/ˌdʒeɪ viː ˈɛm/，"爪哇虚拟机"，Java 程序运行的小世界）里。它通过 **MyBatis**（/maɪˈbeɪtɪs/，"Java 操作数据库的桥梁"）等工具，用 SQL 语句去 MySQL 查数据。MySQL 里的数据按 **table 表**（/ˈteɪbəl/，像 Excel 的一张表）组织。

**⑧ JSON**（/ˈdʒeɪsɑːn/）：后端和前端传数据用的格式，长得像 `{"name":"深圳仓","id":1}`。之前修过一个前端 bug：后端返回的 JSON 里没有 `data` 这个字段，前端直接写 `res.data.buyertoken` 就报 `Cannot read properties of undefined`（"读不到 undefined 的属性"），页面崩了。修法是加**可选链**（optional chaining）`res.data?.buyertoken`——意思是"如果 data 存在才取 buyertoken，不存在就算了，别崩"。

### 4.3 登录请求为什么单独走 admin

登录这条请求路径是 `/admin/api/v1/auth/login`，`auth` = authentication（/ɔːˌθɛntɪˈkeɪʃən/，"认证"），`v1` = version 1（第一版接口）。凡是 `/admin/` 开头的都转给 admin 服务。之前登录报 **502** 是因为 admin 服务刚启动还没来得到 Nacos 报到，网关转不过去——等 30 秒就好。

---

## 第 5 章　十大模块逐页怎么操作

下面是真实菜单结构（来自系统菜单表快照）：**10 个一级 / 31 个二级 / 129 个三级页面**。我按"一级 → 二级 → 三级页面"列出，每个页面告诉你**干什么、典型怎么操作**。操作的通用套路都是第 3.2 节的增删改查，不再重复。

> 读法：先在系统左侧找到对应一级菜单，展开，对照这里的说明点开页面看。

### 5.1 一级：产品（管"卖什么"）

| 二级 | 三级页面（href） | 干什么 / 典型操作 |
|---|---|---|
| 基础产品 | 产品管理 `/erp/product/localproduct` | 维护本地商品主数据：新增商品、填 SKU、看列表 |
| | 标签管理 `/sys/tags` | 给商品打标签，方便分类筛选 |
| 产品属性 | 品牌管理 `/erp/baseinfo/brand` | 维护品牌字典（如 Apple、Anker） |
| | 品类管理 `/erp/baseinfo/category` | 维护品类树（如 3C → 手机配件） |
| 辅料包材 | 辅料管理 `/erp/material/consumable` | 管理包装辅料（气泡膜、胶带） |
| | 箱子管理 `/erp/material/package` | 管理纸箱规格、尺寸、成本 |
| 平台配对 | SKU配对 `/amazon/listing/relation` | 把本地 SKU 和亚马逊平台的 MSKU 对应关系配起来 |
| 工具 | 文件资源 `/sys/fileuser` | 上传/管理附件文件 |
| | AI问答 `/sys/deepseek` | 条条迁来的 AI 助手，见第 6 章 |
| | 团队公告 `/sys/notepad` | 团队内部留言/记事 |

> 名词：**SKU** = Stock Keeping Unit（库存单位），"最小存货单元"，一个具体商品规格的编号；**MSKU** = Amazon 的 SKU。配对就是把两边编号对上，订单才好对应。

### 5.2 一级：销售（管"卖得怎么样"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| listing | 商品分析 `/amazon/sale/listing` | 看每个商品链接的销量、排名、表现 |
| | 趋势分析 `/amazon/listing/analysis` | 看销量/价格趋势曲线 |
| | 销售报表 `/amazon/sales/report` | 按时间/店铺汇总销售额 |
| | 销量详情 `/amazon/sales/details` | 逐笔销量明细 |
| | 销售计划 `/amazon/sales/forecast` | 制定/预测销售目标（forecast 预测） |
| | 商品搜索 `/amazon/listing/catalog` | 搜索平台商品目录 |
| | 促销报告 `/amazon/report/performance` | 看促销活动效果 |
| 订单管理 | 订单列表 `/amazon/sale/order/list` | 核心页：查订单、看状态、发货 |
| | 退货订单 `/amazon/sale/order/refund` | 处理退货退款（refund 退款） |
| | 今日订单 `/amazon/sale/order/today` | 只看今天的订单 |
| | 移除订单 `/amazon/sale/order/remove` | 处理移除/取消 |
| | 手动订单 `/amazon/sale/order/fulfillment` | 手动创建履约订单 |
| FBA报表 | FBA费用 `/amazon/report/fbafee` | 看亚马逊收的仓储/配送费（FBA = Fulfillment by Amazon，亚马逊代发货） |
| | 流量报表 `/amazon/report/pageview` | 看页面浏览量（page view） |
| | FBA滞销 `/amazon/inventory/planning` | 找出卖不动的 FBA 库存 |
| 评论&绩效 | 店铺绩效 `/report/seller` | 看店铺考核指标 |
| | 差评管理 `/report/feedback` | 管理买家差评（feedback 反馈） |

### 5.3 一级：采购（管"货从哪来"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 采购管理 | 采购规划 `/erp/purchase/plan` | 根据销量和库存算要采购多少 |
| | 采购单 `/erp/purchase/orders` | 下采购单给供应商，跟进度 |
| | 加工单 `/erp/purchase/process` | 委外加工的单据 |
| | 请款单 `/finance/paymentRequest` | 申请付款 |
| | 采购换货单 `/erp/purchase/change` | 采购退货换货 |
| | 发货准备 `/erp/purchase/consumable` | 采购发货前准备 |
| 供应协同 | 供应商 `/erp/baseinfo/supplier` | 维护供应商档案 |
| | 采购报价单 `/erp/baseinfo/quote/price` | 供应商报价管理 |
| 采购报表 | 采购入库明细 `/erp/purchase/storageDetail` | 每笔采购入库明细 |
| | 采购统计 `/erp/purchase/summary` | 采购汇总统计 |
| | 采购付款明细 `/erp/purchase/paymentDetail` | 采购付款流水 |
| | 采购详情 `/erp/purchase/detailinfo` | 采购单详情 |
| | 采购时效 `/erp/purchase/time` | 采购周期分析 |

### 5.4 一级：仓库（管"货放在哪、进出多少"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 基础信息 | 仓库列表 `/erp/warehouse/base` | 核心页：维护仓库（自建仓/海外仓）。这里之前修过一个 bug：从"海外仓"入口进来时地址栏参数 `path` 可能为空，原代码 `path.indexOf` 会报错，已改成给默认值 |
| | 仓库地址 `/erp/warehouse/address` | 仓库的详细地址 |
| | 库位列表 `/erp/warehouse/shelf/create` | 管理货架库位（shelf 货架） |
| | 库位库存 `/erp/warehouse/shelf/inv` | 每个库位放了什么、多少 |
| 出入库 | 调库单 `/erp/warehouse/transfer` | 仓库之间调货（transfer 调拨） |
| | 代料单 `/erp/warehouse/exchange` | 物料替换 |
| | 出库单 `/erp/warehouse/outbound` | 货出仓，扣库存 |
| | 入库单 `/erp/warehouse/inbound` | 货进仓，加库存 |
| | 库存盘点 `/erp/warehouse/stocktake` | 盘点实际库存和账面是否一致 |
| 报表 | 库存报表 `/erp/inventory/report/base` | 当前库存汇总 |
| | 每日库存 `/erp/inventory/daily` | 每天的库存快照 |
| | 出入库明细 `/erp/inventory/record` | 每一笔进出记录 |
| | 上下架明细 `/erp/inventory/shelf/operator` | 上架/下架操作记录 |
| | 周转报告 `/erp/inventory/report/turns` | 库存周转率（turnover） |
| | 本地滞销 `/erp/inventory/report/unsalable` | 本地仓卖不动的货 |

> 名词：**出入库**是仓库系统的核心，靠一个**状态机**（state machine，"事物按固定步骤一步步变"）控制：出库单从"草稿 → 已审核 → 已出库"，每一步能做什么由状态决定。这也是之前迁移时重点实现的东西。

### 5.5 一级：发货（管"货怎么送到客户手里"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 物流海关 | 物流公司 `/erp/transportation` | 维护物流承运商 |
| | 发货地址 `/amazon/address` | 发货/收货地址簿 |
| | 标签打印 `/amazon/product/label` | 打印面单标签 |
| | 海关报价 `/amazon/product/customs` | 报关相关 |
| 物流报价 | 集中询价 `/erp/shipment/quote` | 向多家物流询价（shipment 发货） |
| | 报价单 `/erp/shipment/quote_order` | 物流报价单 |
| | 渠道管理 `/erp/shipment/channel` | 管理物流渠道 |
| | 关联设置 `/erp/shipment/quote_set` | 报价关联规则 |
| 发货管理 | FBA发货规划 `/erp/ship/ship_plan` | 计划发往亚马逊 FBA 仓的货 |
| | 发货单 `/erp/shipv2/shipment_add/list` | 创建/管理发货单 |
| | 货件处理 `/erp/shipv2/shipment_handing` | 处理货件（新版） |
| | 货件跟踪 `/erp/ship/shipment_handing` | 跟踪货件状态 |
| | 发货日历 `/sys/holiday` | 按日历看发货安排 |
| 报表分析 | FBA库存 `/amazon/inventory/fba` | 亚马逊 FBA 仓库存 |
| | FBA每日库存 `/amazon/inventory/fba_today` | FBA 每日库存快照 |
| | 发货详情(新) `/amazon/shipdetail/new/report` | 新版发货明细 |
| | 发货统计(新) `/amazon/ship/report_new` | 新版发货统计 |
| | 费用分摊(新) `/amazon/shipfee/report_new` | 把运费摊到商品成本 |
| | 发货时效 `/amazon/shipdetail/time` | 发货用时分析 |
| | 海关申报统计 `/amazon/customs/rpt` | 报关申报统计 |

### 5.6 一级：广告（管"亚马逊广告投放"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 分类广告 | 广告管理 `/amazon/manager` | 管理广告活动/组/关键词 |
| | 广告操作记录 `/amazon/a/record` | 广告调整历史 |
| 广告报表 | 广告统计 `/amazon/a/summary` | 广告花费、点击、转化汇总 |
| | 广告规则 `/amazon/a/rules` | 自动调价/规则设置 |
| | 广告报表下载 `/amazon/a/download` | 导出广告数据 |

> **这一块就是之前"广告服务启动错误"涉及的页面。** 它们依赖 `wimoor-amazon` 和 `wimoor-amazon-adv` 两个服务。之前报错 `Load balancer does not contain an instance for the service wimoor-amazon`，是因为启动脚本 `restore.sh` 只起了 4 个服务，漏了这两个 —— 现在用 `start-all.sh` 起全 10 个，广告页就能正常取数了。

### 5.7 一级：账目（管"平台结算和利润"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 平台账目 | 结算记录 `/amazon/payment/record` | 亚马逊每期结算记录 |
| | 店铺利润 `/finance/profitGroup` | 按店铺看利润 |
| | 利润报表 `/finance/profitReport` | 利润明细报表 |
| | 账期SKU `/finance/settlementsku` | 按 SKU 看账期（settlement 结算） |
| | 业绩报告 `/finance/performanpce` | 业绩汇总 |
| | 赔偿费用 `/amazon/report/reimbursements` | 亚马逊赔偿款 |
| | FBA仓储费 `/amazon/report/storage` | FBA 仓储费明细 |
| | 账期未结算 `/amazon/report/open` | 还没结算的钱 |
| 本地账目 | 其它费用 `/finance/costSharing` | 分摊其他成本 |
| | 批次成本 `/finance/jobCosting` | 按批次算成本（job costing 分批成本法） |
| | 库存货值 `/finance/inventoryValue` | 库存值多少钱 |
| | 采购记账 `/finance/account` | 采购入账 |

> 这些 `/finance/...` 页面之前验收报 **403**（无权限），根因之一是 finance 服务没启动、以及登录会话过期。补齐服务 + 重新登录后正常。

### 5.8 一级：财务（管"正规记账"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 凭证管理 | 凭证录入 `/fin/voucher/create` | 记一笔会计凭证（voucher 凭证） |
| | 查凭证 `/fin/voucher/list` | 查询凭证 |
| 账簿管理 | 总账目 `/fin/ledger/general` | 总账（general ledger） |
| | 明细账 `/fin/ledger/detail` | 明细账 |
| | 科目余额表 `/fin/ledger/balance` | 各科目余额 |
| 财务报表 | 报表项目 `/fin/report/items` | 报表项目配置 |
| | 报表模板 `/fin/report/templates` | 资产负债表/利润表模板 |
| 配置 | 科目管理 `/fin/subjects` | 会计科目表 |
| | 凭证字管理 `/fin/vouchertype` | 凭证类型（收/付/转） |
| | 辅助核算 `/fin/auxiliary/item` | 辅助核算项 |
| | 结账 `/fin/periods` | 期末结账（period 会计期间） |
| | 财务币别 `/fin/currency` | 币种管理（currency 货币） |
| | 汇率管理 `/finance/exchangeRate` | 汇率维护 |

> 注意区分：一级"**账目**"（84）偏业务的平台结算/利润；一级"**财务**"（1012188）偏正规会计做账（凭证、账簿、科目）。两组是不同模块，别混。

### 5.9 一级：设置（管"外部账号对接"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 授权管理 | 1688绑定 `/erp/open1688/bind` | 绑定 1688 采购账号 |
| | 店铺管理 `/amazon/storeAuth` | 亚马逊店铺授权（store auth 店铺认证） |
| | 物流绑定 `/erp/thirdparty` | 第三方物流对接 |
| | 飞书绑定 `/sys/feishu` | 飞书（企业 IM）对接 |
| | 透明计划授权 `/amazon/transparency/auth` | 亚马逊透明计划（防假货） |
| | 账号管理 `/sys/subuser` | 子账号管理 |
| | 角色权限 `/sys/ruleAuth` | 配置角色能看哪些菜单 |
| | 我的应用 | —（无独立页面） |
| | 部门管理 `/sys/dept` | 组织架构部门 |

> **角色权限**这一页和菜单显示直接相关：登录后 `/api/admin/api/v1/menus/route` 接口会按你的角色返回菜单。管理员看到的最全。之前菜单只显示 16 个，是因为代码里写死了 `filterMenuBySystemId(..., "1010")`（只过滤 system 1010 的菜单）；加了开关 `wimoor.admin-scope=all` 后才放开到全量，后来又用收敛脚本按白名单裁剪到 173 条。

### 5.10 一级：系统（管"系统自身的配置"）

| 二级 | 三级页面 | 干什么 / 典型操作 |
|---|---|---|
| 系统管理 | 管理菜单 `/sys/menu` | 直接改菜单表（名称、排序、visible） |
| | 数据字典 `/sys/dict` | 维护下拉选项字典（dict = dictionary 字典） |
| | FBA费设置 `/fbafee/detail` | FBA 费用参数 |
| | FBA中心配置 `/amazon/inbound/fbacenter` | FBA 入仓配置 |
| | 系统任务 `/sys/task` | 定时任务（如每天拉订单） |
| | 公告发布 `/sys/notify` | 发系统公告 |
| 用户管理 | 在线客户 `/sys/online` | 当前在线用户 |
| | 客户订单 `/sys/customer/order` | 客户订单 |
| | 客户管理 `/sys/customer` | 客户档案 |
| | 管理员号 `/sys/subuser` | 管理员子账号 |
| | 套餐管理 `/sys/tariffpackages` | 套餐（tariff 费率/套餐） |
| | 系统角色 `/sys/ruleAuth` | 角色管理 |
| 开发管理 | 文档API `/doc/api/index` | 接口文档 |
| | 代码生成 `/sys/gen` | 代码生成器（gen = generate 生成） |
| | 数据迁移 `/sys/movedata` | 数据迁移工具（migration /maɪˈɡreɪʃən/，"搬家"） |

---

## 第 6 章　条条搬过来的 AI 功能怎么用

这是"条条迁移"最核心的部分，全部并进了 **ai 服务**，前端有 5 个入口页面。

### 6.1 五个入口

| 页面 | 位置 | 干什么 |
|---|---|---|
| AI问答 | 产品 → 工具 → AI问答 `/sys/deepseek` | 跟 AI 对话，问运营问题 |
| AI技能中心 | 工具分组下（菜单 id 1012206）`/sys/ai/skills` | 看有哪些技能（skill）和工具（tool）可调 |
| 选品研究 | 工具分组下（id 1012207）`/sys/ai/research` | 五阶段选品研究引擎 |
| AI运行历史 | 工具分组下（id 1012208）`/sys/ai/history` | 看每次 AI 调用的记录 |
| 销量统计 | 工具分组下（id 1012209）`/sys/ai/sellfox` | 复刻自 Sellfox 的销量统计报表 |

> 这 4 个新入口（技能中心/选品研究/运行历史/销量统计）是 11-25 新增的，而白名单快照是 11-24 做的，所以白名单里没有它们——这是**预期差异**，不是漏配。收敛脚本里专门把它们强制设为可见。

### 6.2 一次 AI 对话背后跑什么（听懂 AI 名词）

你在 AI 问答里输入一句话（**prompt** 提示词 /prɑːmpt/，"催促、提示"），比如"帮我分析这个产品的销量趋势"，背后：

1. **Orchestrator 编排器**（/ˈɔːrkəstreɪtər/，"指挥家"，orchestra 管弦乐队）：拿到你的问题，决定先干什么后干什么——像指挥家安排乐队各声部。这个安排过程叫 **orchestration 编排**。
2. **Runtime 运行时**（/ˈrʌntaɪm/，run + time，"程序正在跑的阶段"）：真正执行每一步的环境。
3. **Skill 技能 / Tool 工具**：AI 能调用的具体本事。比如"查销量"是个技能，"调用卖家精灵接口"是个工具。系统里有 Lili 技能中心（37 个类 + 8 个 JSON 配置）、Skill 运行器（11 个类）。
4. **LLM 大语言模型**（Large Language Model）：AI 的大脑，负责理解和生成文字。真正调用需要模型凭证（api key），目前没有真实凭证，所以多轮真调用没做假验收——这是诚实边界。
5. **MCP**（Model Context Protocol，/ˌɛm siː ˈpiː/，"AI 的通用插头"）：连接 AI 和工具的协议标准。
6. **RAG**（Retrieval-Augmented Generation，/ræɡ/，"先查资料再回答"）：先检索资料再让 AI 生成答案的技术。
7. **选品研究**用的是**五阶段状态机**：一个研究任务按 5 个固定阶段一步步推进。
8. **积分 credits / points + 账本 ledger**：调用卖家精灵、西柚这类付费能力要扣积分，每次收支记在账本（ledger /ˈlɛdʒər/，"账簿"）里。规则是：**AI 对话本身不扣，只有卖家精灵/西柚的调用才扣积分**。

### 6.3 数据落库：重启不丢

条条迁移时特意做了**真实 JDBC 持久化**（persistence /pərˈsɪstəns/，"坚持保存"，即数据重启后还在）：

- 之前 AI 的对话记录、积分、研究结果只放在**内存**（in-memory，"重启就丢"）里；
- 现在用 **JDBC**（Java Database Connectivity，Java 连数据库的标准）写进 `db_ai` 库的 9 张表：对话（JdbcConversationRepository）、积分账本（JdbcPointsLedger）、研究存储（JdbcResearchStore）等。
- 所以现在对话历史、积分余额重启后都还在。

---

## 第 7 章　数据存在哪、菜单从哪来

### 7.1 数据库：MySQL 是唯一账本

- 系统只保留 **MySQL 8** 一个数据库。之前老栈用的 **PostgreSQL**（/ˈpoʊstɡrɛsˌsiːkwəl/，"后浪数据库"）连同它的 320 张空表已经用 `docker compose down -v` 彻底删除（`-v` 连数据卷一起删），现在栈里没有 PostgreSQL 了。
- **Docker**（/ˈdɑːkər/，原义"码头工人"）负责把 MySQL、Redis、Nacos、nginx 这些基础软件以**容器**（container /kənˈteɪnər/，"集装箱"）形式跑起来，用 **Docker Compose**（compose /kəmˈpoʊz/，"组合/作曲"）一次编排多个容器。
- MySQL 里分多个库：`db_admin`（账号、菜单、权限）、`db_ai`（AI 数据）、以及业务库。

### 7.2 菜单：为什么"删掉的页面又冒出来"

这是你之前专门问过的问题，完整解释：

1. 菜单存在 `db_admin.t_sys_menu` 表里，字段有 `id`、`name`（菜单名）、`parent_id`（父级）、`path`（页面路径）、`component`（对应 Vue 页面）、`sort`（排序）、`visible`（是否显示）。
2. 菜单数据来自 Wimoor 原生的全量 dump（229 条记录、14 个一级菜单），其中有一堆白名单外的页面（订制、计算器、VAT、绩效、台账、海外仓、chelsea 定制、旧版重复页等）。
3. 之前我们口头说"去掉某些页面"，但实际只改了权限开关 `admin-scope=all`（放开管理员可见范围），**菜单表里那些页面其实一条都没删、也没隐藏**。所以你登录还是能看到它们 —— 这就是"删了又冒出来"的真相。
4. 这次的修复：新增 `deploy/wimoor-p0/mysql-init/02-menu-slim.sql`，按白名单（126 个 href）+ 条条 4 入口保留，向上保留祖先骨架，其余 **56 项设为 `visible=0`（隐藏）**。运行库里显示数从 225 降到 173。
5. **为什么用隐藏不用删除**：万一哪个页面还要用，把 `visible` 改回 1 就恢复了，不丢数据、**可回滚**。SQL 写成**幂等**（idempotency /aɪˈdɛmpətənsi/，"做一次和做多次效果一样"），重复执行不会出错。

### 7.3 报价服务为什么之前编译不过

你之前反馈"报价缺少仓库依赖 jar"。根因：

- `quote-boot` 的 `pom.xml`（Maven 的项目配置文件，Maven /ˈmeɪvɪn/ 是管依赖和打包的管家）里声明了一个 **system 作用域的依赖**：`sxjd-open-platform-sdk-1.3.9-RELEASE.jar`，路径指向本地 `lib` 目录。
- 但这个 jar 在整个仓库/系统里都不存在，全源码里也没有任何一行代码 import 它的类 —— 是个遗留的无用依赖。
- 修复：直接从 `pom.xml` 删除这个依赖声明，报价服务就能正常编译打包了。这样不用去引入一个来路不明的私有 jar。

> 另一个类似问题：erp 服务依赖两个私有 jar（`biz.jar`、`alibaba.message.jar`），这两个是真用到的，已经 `git add -f` 强制入库，并在 CI（自动构建）里用 `mvn install:install-file` 显式安装。`CI/CD`（Continuous Integration/Delivery，"持续集成/交付"）用 GitHub Actions 的 **workflow**（工作流）实现，编译产物叫 **artifact**（/ˈɑːrtɪfækt/，"人工制品"，编译出来的成品）。

---

## 第 8 章　出问题怎么看、怎么修

### 8.1 排查表（先看这张）

| 现象 | 大概率原因 | 怎么办 |
|---|---|---|
| 网页完全打不开 | 沙箱重启，nginx/容器停了 | 跑 `bash start-all.sh` |
| 登录报 502 | admin 服务刚起，还没在 Nacos 注册 | 等 30 秒再试；看 `/tmp/wimoor-p0-logs/admin.log` |
| 某个页面报 503 | 对应服务没起（如 quote / finance / amazon-adv） | 确认 10 个 jar 都在，重跑 `start-all.sh` |
| 报 "Load balancer ... no instance for service wimoor-amazon" | 广告/amazon 服务没启动，Nacos 通讯录里没有它 | 用 `start-all.sh` 起全服务，别用只起 4 个的旧 `restore.sh` |
| 页面跳回登录页 | 会话（session）过期 | 重新登录；验收脚本会自动重登 |
| 前端报 `Cannot read properties of undefined` | 后端返回的 JSON 缺字段 | 前端加可选链 `?.` 保护（已修 buyertoken、warehouse path、channel 三处） |
| `/api/...` 请求返回网页 HTML 而不是数据 | nginx 没配 `/api/` 转发 | 确认 nginx 有 `location /api/` 重写规则（已修） |
| 菜单里有多余页面 | 菜单没收敛 | 重新执行 `02-menu-slim.sql` |
| 菜单只剩 16 个 | `admin-scope` 没放开 | 确认配置 `wimoor.admin-scope=all` 并清缓存 |
| 编译报找不到 jar | 私有 jar 没安装/依赖多余 | 真依赖用 `install-file` 装；无用依赖（如 sxjd）从 pom 删掉 |
| 外网链接失效 | 临时隧道进程被重启冲掉 | 重生成隧道，或换固定域名（Cloudflare Tunnel） |

### 8.2 日志去哪看

所有服务的运行日志在 `/tmp/wimoor-p0-logs/` 下，一个服务一个文件：`gateway.log`、`admin.log`、`erp.log`、`amazon.log`、`finance.log`、`ai.log` 等。

排错套路：
1. 先 `curl` 探活，看是哪个端口/服务不通；
2. 去对应 `.log` 里搜 `ERROR`、`Exception`、`fail`；
3. 看 Nacos 里服务注册了没：`curl http://127.0.0.1:8848/nacos/v1/ns/instance/list?serviceName=wimoor-admin`。

### 8.3 健康检查

**health check**（/hɛlθ tʃɛk/，"体检"）：访问服务的 `/actuator/health` 看返回是不是 UP。之前验收还用 **Playwright**（/ˈpleɪraɪt/，play 玩 + wright 工匠，"让浏览器按剧本自动点的剧作家"）做**逐页巡检**（page acceptance）：用**无头浏览器**（headless，没界面后台偷偷跑）自动登录、逐页打开、检测白屏/JS 致命错误/跳登录，结果存成 JSON 证据文件。

---

## 第 9 章　一句话记住 + 名词速查

### 9.1 一句话讲给朋友听

> **nginx 收快递、gateway 当总机、Nacos 是通讯录、各个微服务是部门、MySQL 是档案室、Redis 是便签本；条条的能力住进了 ai 部门；沙箱一重启就得喊 start-all.sh 把大家叫回来上班。**

### 9.2 全书名词速查（详细版见配套《名词》文档）

| 名词 | 一句话 | 在系统里的位置 |
|---|---|---|
| nginx | 大门/门面 | 8080 端口，发网页 + 转 `/api/` 请求 |
| gateway | 总机 | 所有后端请求统一入口，按路径路由 |
| Nacos | 通讯录 | 8848 端口，服务注册与发现 |
| 微服务 / jar | 部门 / 小程序 | 10 个独立运行的 Java 程序 |
| MySQL | 档案室 | 13306 端口，存所有业务数据 |
| Redis | 便签本 | 6379 端口，存会话和缓存 |
| session / token | 工作证 | 登录后发的凭证，存在浏览器和 Redis |
| CRUD | 增删改查 | 每个列表页的按钮 |
| visible | 可见开关 | `t_sys_menu` 表的字段，1 显 0 隐 |
| 幂等 | 重复执行不出错 | `02-menu-slim.sql` 的特性 |
| 沙箱重启 | 环境定时重置 | 任务"总失败"的真正原因 |
| start-all.sh | 一键启动 | 重启后拉起全部 10 个服务 |
| 403 / 502 / 503 | 权限 / 网关 / 服务不可用 | 验收中常见的错误码 |

---

**读完这本书，你应该能回答：** 系统是什么、怎么登录、每个菜单页面干什么、点一下背后跑了什么、数据存哪、菜单为什么删了又冒出来、报错了看哪。如果有哪句还是没懂，把那句原文发给配套《名词》文档对照，或直接问我。
