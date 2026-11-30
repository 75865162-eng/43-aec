# 直销广告主广告授权改造说明（2026-11-30）

## 一、背景与身份确认

用户明确：**我是直销广告主（Direct Advertiser）**，并提供亚马逊官方《Ads API 配置手册》。

对照官方文档，直销广告主的关键规则：
1. **自己授权自己**：用 API 管自己账号的广告，不经第三方/OAuth 中转（与"不走 OAuth/wimoor 中转"要求一致）。
2. **三件凭证必须同源**：`Client ID + Client Secret + Refresh Token` 必须来自同一个 LWA 应用（自己在 developer.amazon.com 建的 Security Profile）。refresh token 由这对 client_id/secret 签发，换 token 时也必须用它俩。
3. **区域端点分开**（文档 1.3）：

| 用途 | NA | EU | FE |
| --- | --- | --- | --- |
| 用户授权页 | www.amazon.com/ap/oa | eu.account.amazon.com/ap/oa | apac.account.amazon.com/ap/oa |
| 换 token | api.amazon.com/auth/o2/token | api.amazon.co.uk/auth/o2/token | api.amazon.co.jp/auth/o2/token |
| API host | advertising-api.amazon.com | advertising-api-eu.amazon.com | advertising-api-fe.amazon.com |

## 二、改造前现状（会导致配不通）

- 旧"手动配置"只收 `refreshToken`，client_id/client_secret 从 `t_amz_region` 读，而 seed 里这两字段**留空** → 用空凭证换 token 必失败。
- 换 token 端点硬编码 `api.amazon.com/auth/o2/token`，EU/FE 站点有隐患。
- 即之前做的手动方式对**直销广告主不完整**。

用户拍板：①前端补三件套（像店铺授权一样自助填）；②token 端点按文档分 NA/EU/FE。

## 三、本次改动（已完成，本地 main）

### 后端（wimoor-amazon-adv）
| 文件 | 改动 |
| --- | --- |
| `IAmzAdvAuthService.java` | `saveByRefreshToken` 签名改为 `(groupid, region, refreshToken, clientId, clientSecret)` |
| `AmzAdvAuthServiceImpl.java` | ①三件套按区域落库到 `t_amz_region` 并同步刷新 `regionMap` 缓存（关键：refreshToken 走缓存，不刷新仍读空值）；②新增私有 `getTokenUrl(region)` 按 NA/EU/FE 选端点；③`refreshToken()` 与 `captureAmzAdvAuthByCode()` 改用区域化端点 |
| `AdvertController.java` | `/saveByRefreshToken` 接口接收 `clientId/clientSecret` 并透传 |

### 前端（wimoor-ui）
| 文件 | 改动 |
| --- | --- |
| `views/amazon/storeAuth/components/authadv.vue` | 手动配置区改为"直销广告主使用 LWA 凭证直接配置"，新增 LWA Client Id / Client Secret（show-password）/ Refresh Token 三输入框，`saveRefreshToken` 提交三件套 |

说明：前端 `authApi.js` 的 `saveByRefreshToken(data)` 原样透传 POST body，无需改动。

## 四、编译验证（已通过）

- 后端：`mvn -pl wimoor-amazon-adv/amazon-adv-boot -am -DskipTests compile` exit 0，3 个改动 class 于 20:06 重新生成。
- 前端：`NODE_OPTIONS=--max-old-space-size=4096 npx vite build` → `✓ built in 1m 5s`，新文案"直销广告主使用 LWA 凭证直接配置"已进入打包产物 `dist/static/js/authadv-CVgmxeJi.js`。
- `authApi.js` 无需改动（原样透传 POST body）。

## 五、待部署（需用户明确授权后才执行）

1. 后端 jar：`wimoor-amazon-adv/amazon-adv-boot` 重编译产物 → 替换生产 `amazon-adv-boot.jar`，重启 adv 服务。
2. 前端：`wimoor-ui` 构建产物 static 全量上传，保留 MOOCY 官网 index（用户有意覆盖，勿恢复 ERP 登录页）。
3. 无需改库表结构：`t_amz_region` 已存在 client_id/client_secret 字段，凭证由前端表单按区域写入。

## 六、用户操作清单（拿到凭证后）

在广告授权弹窗"直销广告主使用 LWA 凭证直接配置"区填写：
- 店铺名称、站点（NA/EU/FE，与广告账号所在区域一致）
- **LWA Client Id**：`amzn1.application-oa2-client.xxxx`
- **LWA Client Secret**
- **Refresh Token**：`Atzr|...`（必须与上面 client_id/secret 是同一个 LWA 应用签发的）

保存后系统自动：按区域落库凭证 → 用区域端点换 access token → 抓 `/v2/profiles` 广告账号。

### 注意事项
- 三件套必须同源，混用不同应用的凭证会换 token 失败（400 invalid_grant / invalid_client）。
- **advpoint 存的是纯 host 不带协议**（如 `advertising-api.amazon.com`），代码会自行拼 `https://`；填完整 URL 会拼错。
- 一个 LWA 应用可覆盖多区域，同一套凭证需分别在每个用到的区域保存一次（按 region 存储）。
- Refresh token 有效期：2026-07-30 及以后签发的广告 scope token 自同意日起 365 天；到期需重新授权。
