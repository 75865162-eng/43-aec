# 广告服务修复 + 手动授权方式现状说明（2026-11-30）

## 一、用户诉求
1. 打开广告（授权）能力
2. 新增手动配置的广告授权方式，像店铺授权一样

## 二、关键发现：手动授权代码早已存在
- 后端接口：`POST /amazonadv/api/v1/advert/saveByRefreshToken`（`AdvertController:396` + `AmzAdvAuthServiceImpl:276`）
  - 直接接收 `groupid / region / refreshToken`，存库 → 调 `refreshToken()` 换 access token → `captureProfiles()` 抓广告 profile，全程不走 OAuth 回调
- 前端表单：已上线（`authadv-D4gxoRbh.js`），文案"或：使用 Refresh Token 直接配置（无需登录亚马逊）"，字段：店铺名称(groupid)/站点(region)/Refresh Token，保存按钮调 `saveByRefreshToken`
- 结论：**"新增手动授权方式"无需重写代码，代码已就绪，只是服务起不来所以形同虚设**

## 三、广告服务崩溃根因与修复
### 根因
`AmazonAdvApplication` 启动类扫描范围写成 `@SpringBootApplication(scanBasePackages={"com.wimoor.amazon.adv.*"})`（全仓仅它这么写），漏扫 `com.wimoor.common.service.util` 下的 `@Component` bean。
生产 4-util 版 `StorageService` 注入 `LocalDiskApiUtil`，该 bean 未被注册 → `NoSuchBeanDefinitionException` → 启动失败，systemd 无限重启（NRestarts 曾达 379）。

### 修复（已执行）
- 本地干净源码重编译 `wimoor-amazon-adv/amazon-adv-boot`，产物 `StorageService` 为 3-util 版（OSS/FTP/MinIO，不含 LocalDiskApiUtil 依赖），md5 `2a6abadfcc457a693d0249ad3aa2ec92`
- 备份生产 jar：`/opt/wimoor/releases/cbb97e74fc7e/jars/amazon-adv-boot.jar.bak_pre_advfix_20261130`
- 替换 + 重启，`reset-failed` 清标记

### 验证结果
- `systemctl is-active` = active，`NRestarts=0`，`Started AmazonAdvApplication in 11.354s`
- 20 秒后仍 active，不再崩溃循环
- Nacos 服务列表出现 `wimoor-amazon-adv`（7 个服务）
- `POST /amazonadv/api/v1/advert/saveByRefreshToken` 返回 403（需鉴权，服务与路由正常）
- 旧 bean 错误为历史日志，非本次启动

## 四、待办阻塞点：广告区域凭证未初始化
- `t_amz_region`（`db_amazon_adv`，同时 `db_amazon` 也有）**两库均为空**
- 该表存广告应用的 `client_id/client_secret` + `advpoint`（NA/EU/FE 三区域）
- `saveByRefreshToken` → `refreshToken()` 会用 `getRegion(region).getClientId()/getClientSecret()` 去 `api.amazon.com/auth/o2/token` 换 token；表空则 NPE
- OAuth 方式（`bindUrl`）也依赖该表的 client_id
- **必须用户提供广告应用 LWA 凭证（client_id/client_secret）才能完成**

### 用户已选择
"我提供广告应用凭证" —— 等待用户提供 NA/EU/FE 三区域凭证（若共用一套应用则给一套）

### 拿到凭证后的操作（待执行）
```sql
-- db_amazon_adv
INSERT INTO t_amz_region(code,name,advname,advpoint,client_id,client_secret,createtime)
VALUES ('NA','北美','North America','https://advertising-api.amazon.com','<client_id>','<client_secret>',NOW());
-- EU: https://advertising-api-eu.amazon.com ; FE: https://advertising-api-fe.amazon.com
```
- 注意：店铺 SP-API 用另一应用 `amzn1.application-oa2-client.ec64272f75624b9aa078739978a000cf`，广告 scope 为 `advertising::campaign_management`，是否可复用取决于该应用是否开通 advertising scope
- 区域端点参考 `AdvertController.bindUrlAction`：NA=www.amazon.com/ap/oa，EU=eu.account.amazon.com/ap/oa，FE=apac.account.amazon.com/ap/oa

## 五、相关改动/部署清单
| 项 | 状态 |
|---|---|
| 手动授权后端接口 | 已存在，无需改 |
| 手动授权前端表单 | 已上线，无需改 |
| 广告服务崩溃修复 | 已完成部署并验证 |
| t_amz_region 凭证初始化 | **待用户提供凭证** |
| git 代码改动 | 无（本次仅重编译既有源码，服务修复靠替换 jar；源码本身未改） |

## 六、旁路说明
- 本次只替换 adv 后端 jar，未动前端、未动 MOOCY 官网
- gen/quote 服务已于上一轮暂停（systemctl stop + disable），本次未恢复
