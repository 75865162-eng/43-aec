#!/usr/bin/env node
/**
 * 变更识别（Java+MySQL 栈）：分析 git diff，输出变更档位（ui/svc/full）、受影响服务与类型。
 * 设计原则：正向白名单才进 fast/ui，其余一律 full；识别失败回退 full。
 *
 * tier:
 *   ui   - 仅前端/文档改动，后端 jar 全部可复用，仅部署前端
 *   svc  - 仅业务服务源码改动，映射到一个或多个 systemd 服务，只编译/重启这些服务
 *   full - 公共模块/pom/部署脚本/SQL/高风险语义/新增删除/识别异常，全量编译与重启
 *
 * 输出 GITHUB_OUTPUT: tier=ui|svc|full, services=svc1,svc2, types=...
 */
import { execFileSync } from "node:child_process";
import { writeFileSync } from "node:fs";

function git(args) {
  return execFileSync("git", args, { encoding: "utf-8" }).trim();
}

function changedFiles() {
  const base = process.env.BASE_SHA;
  let out = "";
  try {
    if (base) {
      out = git(["diff", "--name-status", base, "HEAD"]);
    } else {
      // 无 base：比较上一次提交
      out = git(["diff", "--name-status", "HEAD~1", "HEAD"]);
    }
  } catch {
    // 首次提交等无父提交场景：视为全量
    return null;
  }
  const files = [];
  for (const line of out.split("\n")) {
    if (!line.trim()) continue;
    const [status, ...rest] = line.split("\t");
    files.push({ status: status[0], path: rest.join("\t") });
  }
  return files;
}

// 源码模块目录 -> systemd 服务名（与 server-deploy.sh / setup-systemd.sh 的 svc 列表一致）
const MODULE_TO_SERVICE = {
  "wimoor/wimoor-gateway/": "gateway",
  "wimoor/wimoor-admin/": "admin",
  "wimoor/wimoor-erp/": "erp",
  "wimoor/wimoor-amazon/amazon-boot/": "amazon",
  "wimoor/wimoor-amazon-adv/amazon-adv-boot/": "amazon-adv",
  "wimoor/wimoor-finance/": "finance",
  "wimoor/wimoor-data/": "data",
  "wimoor/wimoor-gen/": "gen",
  "wimoor/wimoor-quote/quote-boot/": "quote",
  "wimoor/wimoor-ai/": "ai",
};

// 高风险路径：命中即 full（controller/api/mapper 只要能唯一映射到服务，走 svc 增量）
const HIGH_RISK = [
  /^deploy\//, /^\.github\//, /^docker-compose/, /^nginx\.conf/,
  /mysql-init\//, /\.sql$/, /^scripts\//,
  /SysMenuServiceImpl\.java$/, /\/auth\//, /\/security\//,
  /\/worker\//, /\/scheduled\//,
  /pom\.xml$/, /package(-lock)?\.json$/,
];
// 高风险语义：文件名/路径含这些词即 full
const HIGH_RISK_WORD = /(auth|permission|rbac|tenant|scope|security|encrypt|credential|session|audit|isolation|migration|schema)/i;
// 安全白名单：仅这些路径允许进 fast（ui 档）；服务源码单独走 svc 映射
const SAFE_UI = [
  /^wimoor\/wimoor-ui\/src\/views\/.*\.vue$/,
  /^wimoor\/wimoor-ui\/src\/.*\.(css|scss|svg|js|ts|json)$/,
  /^wimoor\/wimoor-ui\/public\/.*\.(json|ico|svg|png|html)$/,
  /^wimoor\/wimoor-ui\/index\.html$/,
  /^deploy\/wimoor-p0\/html\//,
];
const SAFE_DOC = [/^docs\//, /^outputs\//];
const MAX_FAST_FILES = 20;

function classify(files) {
  if (files === null) return { tier: "full", services: [], types: ["unknown"], reason: "无基线，按全量处理" };
  if (files.length === 0) return { tier: "full", services: [], types: ["none"], reason: "未识别到变更文件" };

  const types = new Set();
  const services = new Set();
  let highRisk = false;
  let allUI = true;
  let allSafeUI = true;

  for (const { status, path } of files) {
    // 新增/删除/重命名 -> full（防御夹带）
    if (status === "A" || status === "D" || status === "R") highRisk = true;

    // 分类类型（沿用原逻辑，报告用）
    if (/\.sql$|mysql-init\//.test(path)) { types.add("database"); highRisk = true; }
    else if (/SysMenuServiceImpl|permission|auth|security|tenant|scope/i.test(path)) { types.add("permission"); highRisk = true; }
    else if (/\/worker\/|\/scheduled\//.test(path)) { types.add("worker"); }
    else if (/\/controller\/|\/api\//.test(path)) { types.add("api"); }
    else if (/pom\.xml$|package(-lock)?\.json$|^\.github\/|^deploy\//.test(path)) { types.add("infra"); highRisk = true; }
    else if (/\.vue$|\.css$|\.scss$/.test(path)) { types.add("ui"); }
    else { types.add("business"); }

    if (HIGH_RISK.some((re) => re.test(path)) || HIGH_RISK_WORD.test(path)) highRisk = true;

    // 判断是否纯前端/文档
    const isSafeUI = SAFE_UI.some((re) => re.test(path));
    const isDoc = SAFE_DOC.some((re) => re.test(path));
    if (!isSafeUI && !isDoc) allSafeUI = false;

    // 判断是否全部落在 ui 目录（含 public/index.html 等，非白名单但仍是前端）
    const isUIDir = /^wimoor\/wimoor-ui\//.test(path) || /^deploy\/wimoor-p0\/html\//.test(path);
    if (!isUIDir && !isDoc) allUI = false;

    // 映射到服务：仅 Java 源码/资源文件，且必须能唯一映射
    const isJavaUnderModule = /\.java$|\.xml$|\.properties$|\.yml$|\.yaml$/.test(path);
    for (const [prefix, svc] of Object.entries(MODULE_TO_SERVICE)) {
      if (path.startsWith(prefix)) {
        services.add(svc);
        // 服务目录下的非代码文件（如 resource 配置）同样视为该服务变更
        break;
      }
    }
    if (isJavaUnderModule && services.size === 0) highRisk = true;
  }

  let tier;
  let reason;
  if (highRisk) {
    tier = "full";
    reason = `命中高风险路径/语义或非白名单文件（${files.length} 个文件）`;
  } else if (allSafeUI && files.length <= MAX_FAST_FILES) {
    tier = "ui";
    reason = `全部落在 UI/文档白名单（${files.length} 个文件）`;
  } else if (allUI && services.size === 0) {
    // 前端目录内非白名单文件（如 public/version.json、index.html）：仍属纯前端
    tier = "ui";
    reason = `全部落在前端目录（${files.length} 个文件）`;
  } else if (services.size > 0) {
    tier = "svc";
    reason = `服务源码改动，映射到 ${[...services].join(",")}（${files.length} 个文件）`;
  } else {
    tier = "full";
    reason = `未识别到可安全裁剪的变更（${files.length} 个文件）`;
  }

  return { tier, services: [...services].sort(), types: [...types], reason };
}

try {
  const files = changedFiles();
  const result = classify(files);
  const report = {
    tier: result.tier,
    services: result.services,
    types: result.types,
    reason: result.reason,
    changedCount: files ? files.length : -1,
  };
  if (process.env.GITHUB_OUTPUT) {
    const lines = [
      `tier=${result.tier}`,
      `services=${result.services.join(",")}`,
      `types=${result.types.join(",")}`,
      `reason=${result.reason.replace(/[\r\n]/g, " ")}`,
    ];
    writeFileSync(process.env.GITHUB_OUTPUT, `${lines.join("\n")}\n`, { flag: "a" });
  }
  console.log(JSON.stringify(report, null, 2));
} catch (err) {
  // 任何异常都回退 full（安全兜底）
  console.error("变更识别异常，回退 full:", err.message);
  if (process.env.GITHUB_OUTPUT) {
    writeFileSync(process.env.GITHUB_OUTPUT, "tier=full\nservices=\ntypes=unknown\nreason=识别异常回退full\n", { flag: "a" });
  }
  process.exit(0); // 不阻断构建，只是保守地按 full 处理
}
