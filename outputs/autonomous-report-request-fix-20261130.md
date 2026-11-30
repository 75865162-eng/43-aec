# 系统自主申请报表能力修复报告（第三项）

日期：2026-11-30
分支：main
修复提交：`8ae4fe31`（已推送 GitHub，rebase 于远端 `76349bc4` 之上）

## 一、问题背景

上一轮"升级到完成"靠**手工回补孤儿报表**（亚马逊已生成但系统未追踪的 DONE 报表）让前端出数。遗留的第三项是：**系统自主申请新报表的能力未修**——即调度/手动触发的 createReport 从未真正申请报表。

## 二、定位过程（先厘清，不猜）

用独立 Java 探针 + 生产同款 SDK（`amazon-sp-api-2.0.0.jar`）逐层排除：

| 假设 | 验证方法 | 结论 |
|---|---|---|
| SDK 缺 AWS SigV4 签名 | 反编译生产 jar：`ApiClient`/`LWAAuthorizationSigner` 只注入 `x-amz-access-token` | 确有此现象，但非根因 |
| AWS 凭证为 NULL 导致失败 | 探针用生产凭证+同款 SDK 本地/生产服务器同步+异步调用 createReport | **均 202 成功**，排除 |
| 网络/环境差异 | 探针上传生产服务器直连 | 202 成功，排除 |
| runMap 跳过 / 限流 / getAllAuth 空 | 查限流表（空）、等价 SQL（getAllAuth=1、市场=4） | 全部排除 |
| **调度传的 type 与代码期望不匹配** | 查 Quartz 任务 path + `findByTypeCode` 实现 | **根因确认** |

### 真正根因

- Quartz 13 个申请报表的 `path`（如 `/requestReport/FBAReturnsReport`）传的是报表类型**短名**（对应 `t_amz_report_request_type.ename`）。
- 但 `HandlerReportServiceImpl.requestReport(...)` 第一行 `findByTypeCode(reportType)` → `ReportRequestTypeServiceImpl.findByTypeCode()` **只按 `code` 列**（`GET_...` 标准代码）查询。
- 传短名 → 返回 `null` → `if(type==null) return;` → **直接返回，从未申请任何报表**。
- 现象：日志每 5 分钟打"申请报表"，但 `t_report_requestrecord` 数月不增长。

## 三、修复（最小改动，8 行）

文件：`ReportRequestTypeServiceImpl.java`

```java
QueryWrapper<ReportRequestType> query=new QueryWrapper<ReportRequestType>();
query.eq("code", requestType);
ReportRequestType type = this.getOne(query);
if (type != null) {
    return type;
}
// 调度与手动触发传的是 ename 短名(如 FBAReturnsReport)，兼容按 ename 查询
QueryWrapper<ReportRequestType> enameQuery=new QueryWrapper<ReportRequestType>();
enameQuery.eq("ename", requestType);
return this.getOne(enameQuery);
```

设计要点：
- **code 优先**：不影响 `getReporttype()` 等按 code 查询的既有调用点。
- **ename 兜底**：覆盖所有调度与手动短名触发。一处修复覆盖全部调用方，不改数据契约。

## 四、部署

- 本地重编译 `amazon-boot` 模块（`mvn -pl wimoor-amazon/amazon-boot -am package`，BUILD SUCCESS）。
- 反编译验证新 jar 字节码含 code + ename 两段查询。
- 旁路替换生产 jar（`/opt/wimoor/releases/9ab89bba7742/jars/amazon-boot.jar`），md5 `3062cfc5` → `0daa8cb1`；旧 jar 备份 `.bak_pre_typecode_20261130`。
- 重启 `wimoor-amazon`，等待服务就绪（403=需鉴权，正常）。
- **保留 MOOCY 官网**（本轮只换后端 jar，未动前端 index.html）。

## 五、端到端验证（决定性）

| 验证项 | 结果 |
|---|---|
| 触发 `/requestReport/SalesAndTrafficBusinessReport`（短名） | 返回 200，`t_report_requestrecord` 20 → 23（新增 3 条 `GET_SALES_AND_TRAFFIC_REPORT`）|
| 亚马逊生成 | 2 条转 `DONE` 并带 `reportDocumentId` |
| 系统下载解析（11:40 处理调度） | 2 条转 `success`，`treatnumber=2` ✅ |
| 触发 `/requestReport/FbaFeeReport`（短名） | 返回 200，23 → 26（新增 3 条 `GET_FBA_ESTIMATED_FBA_FEES_TXT_DATA`）|
| 亚马逊生成（11:50 更新调度） | 2 条 `DONE` + 1 条 `CANCELLED`（后者为亚马逊侧正常状态）|
| 修复前对照 | 触发同名短名等待 60/75 秒，记录数不变、无新增 |

**结论**：系统已具备自主申请报表 → 落库 → 亚马逊生成 → 系统下载解析 → 状态 success 的完整闭环能力。第三项"系统自主申请新报表能力未修"已修复完成。

## 六、如实说明

- FBA 费用 3 条在 11:50 刚转 DONE，下载解析由下一轮 11:55"处理报表"调度完成（SalesAndTraffic 已在 11:40 完整验证该环节，机制一致）。
- 流量报表解析后写入 `t_amz_product_pageviews_download` 暂存表，前端读主表 `t_amz_product_pageviews`，仍需 `downloadRefresh` 归位（此为上一轮已处理的既有设计，非本轮改动范围）。
- 本轮只改后端一个方法，未触碰前端、数据契约或 MOOCY 官网。

## 七、产物

- 代码提交：`8ae4fe31`（main，已推送）
- 本报告：`outputs/autonomous-report-request-fix-20261130.md`
