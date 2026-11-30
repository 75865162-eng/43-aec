# 完整部署验证 + CA/MX 数据同步诊断（2026-12-01）

## 一、完整部署端到端验证：通过

低峰时段用新版 `server-deploy.sh`（含 nginx 挂载修复 + fd 锁修复）跑了一次 full 档全量部署。

### 部署过程中发现并修复的真实 Bug：部署锁永久泄漏

- **现象**：第一次执行部署被互斥锁挡住（`已有部署进行中，本次放弃`）。
- **根因**：`server-deploy.sh` 用 `exec 9>"$LOCK"` 加 `flock` 做互斥，但 fd 9 没有 close-on-exec。回退路径 `start-all.sh` 里 `nohup java ... &` 启动的后端进程继承了 fd 9（实测 PID 509086 = quote-boot 持有 `/opt/wimoor/.deploy.lock`）。部署脚本退出后 java 仍持有锁 → **后续所有部署被永久挡死**。
- **修复**（本地已改并推送）：
  - `server-deploy.sh`：调用 `start-all.sh` 时加 `9>&-`（启动 / 回滚两处）。
  - `start-all.sh`：`nohup java ... 9>&- &`（双保险，单独调用也不泄漏）。
- 同时释放了残留的孤儿 quote 进程（quote 本就按用户要求处于暂停状态）。

### 部署结果

| 项 | 结果 |
|---|---|
| 部署报告 | `result=success`，版本 `4104d0aaae47` |
| 原子切换 | current → `/opt/wimoor/releases/4104d0aaae47` |
| nginx 挂载修复 | **生效**：443=200、8080=200，certs 证书就位、容器内 index.html 可见 |
| 验收 | 8 PASS + 2 SKIP（轻量模式），MOOCY 品牌页正常 |
| 服务 | gateway/admin/erp/amazon/amazon-adv/finance/data 全部 active（gen/quote 按要求暂停） |
| 部署锁 | 部署后 `锁空闲`，java 不再持有（fd 修复生效） |

> 注：本次走了 `start-all.sh` 回退路径（systemd 在该环境不可用），恰好验证了 fd 修复在回退路径下同样有效。全程未做第二次全量重传——rsync 基线 `.incoming` 保留，本次仅增量同步了 2 个修复脚本 + 校验清单。

## 二、CA / MX 数据同步不全：根因诊断

### 现象（实测数据）

| 数据 | US | CA | MX |
|---|---|---|---|
| `t_product_info` 商品数 | 202 | 17 | 16 |
| 订单报表 SKU 数 | 98 | 18 | 3 |
| 商品 createdate 范围 | 2018~2026 持续更新 | 停在 2017~2020 | 停在 2017~2020 |
| 报表请求条数 | 15+（订单/库存/退货/账期/费用/流量齐全） | 2 | 2 |

另有 **175 条 `marketplaceid=NULL` 的商品**：163 条 name 与 US 完全重合、唯一 name 数=131（与 US 一致），createdate 全 NULL —— 是**早期 US 数据的残缺副本**，不是 CA/MX 数据。

### 排查过程（排除项）

1. **授权/站点配置正常**：NA 统一授权（sellerid A15ERE5CU8QFV0），seller_market 覆盖 US/CA/MX/BR 四站点，均未 disable。
2. **报表发起遍历所有站点**：`requestReport` → `getAllAuth()` → 每个 auth 遍历 `findbyauth()` 的全部 marketplace，US/CA/MX/BR 都会请求。
3. **报表请求确实覆盖 CA/MX**：请求记录里有 CA/MX 的销售流量 + FBA 费用报表，且处理成功。
4. **入库唯一键正常**：`t_product_info` 唯一键 `(amazonAuthId, marketplaceid, sku)` 含站点，US/CA/MX 相同 SKU 不会互相覆盖。

### 根本原因

**系统没有"发现新商品"的闭环，只有"刷新已有商品"的闭环。**

- 商品刷新核心 `ProductListingsItemServiceImpl.runApi()`：
  1. 从 `t_amz_product_refresh_type` 队列取一个**已存在的 pid**；
  2. `getById(pid)` 拿到**已有商品**的 sku/asin/marketplaceid；
  3. 用已有 SKU 调 `getListingsItem` 拉详情**更新**。
  - → 它只更新库里已有的商品，**永远不会新增 SKU**。
- 新增商品只能靠 **Listings 全量报表**（`GET_MERCHANT_LISTINGS_ALL_DATA` / `reportAmzProductAllListService`）。但该报表：
  - 报表类型表里有定义（id=1），但**报表请求记录里从未出现过**——从未被请求、下载、解析入库；
  - 定时任务里只有 `订单/库存/结算` 报表发起 + `Listing拉取-6h`（=刷新已有），**没有 Listings 全量报表发起任务**。

**结论**：CA/MX 现有的 17/16 条是 2020 年前的历史遗留数据，此后系统再未为这两个站点新增过商品；US 的 202 条同样不再增长，只是历史基数大。商品数差异是"历史积累差异 + 全量发现链路缺失"共同导致，并非 CA/MX 授权失效或报表请求失败。用户看到的"US 200 多条、CA 应该差不多"符合预期业务（同一批 MOOCY 商品在北美多站点铺货），但系统当前不具备把 CA/MX 全量商品拉回来的能力。

### 建议的修复方向（需产品决策）

1. **补齐 Listings 全量报表闭环**（根治）：新增 Listings 报表发起定时任务（按 auth × 站点），确保 `GET_MERCHANT_LISTINGS_ALL_DATA` 被请求 → 下载 → `reportAmzProductAllListService` 解析入库。该 service 的 `treatResponse` 已支持按站点写 `marketplaceid`，链路现成，缺的是"发起 + 调度"。
2. **清理 175 条 NULL 脏数据**：确认后可删除或回填 marketplaceid（它们与 US 商品重合，属历史重复残缺副本）。
3. **一次性补同步**：对 CA/MX 手动触发一次 Listings 全量报表请求 + 处理，观察是否能拉回接近 US 数量级的商品。
4. **风险提示**：SP-API 的 `GET_MERCHANT_LISTINGS_ALL_DATA` 在部分站点已迁移到 `GET_LISTINGS_REPORT`（listingsItems），需先确认当前账号可用的报表类型，必要时更新 `code` 与解析逻辑。

> 以上 1-3 属于数据链路改动与生产数据操作，未擅自执行，等你决策后再做。

## 三、代码与服务器状态

- 本次仅改了 `deploy/wimoor-p0/server-deploy.sh`、`deploy/wimoor-p0/start-all.sh`（fd 锁修复），均已提交并推送 AEC 仓库。
- 临时 SSH 公钥、本地密钥、测试脚本均已清理；服务器原有 CI 部署 key 与密码登录未受影响。
- 生产服务运行正常，8080/443=200，部署锁空闲。
