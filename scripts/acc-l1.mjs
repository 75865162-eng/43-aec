#!/usr/bin/env node
// L1 全页面可见性验收（G-01~G-05）—— 依据《AEC智能ERP-生产级验收标准-v1.0》
// 覆盖附录B的21个核心页面：页面200/无console error/接口2xx/无空白/无越权
import { chromium } from 'playwright';
import fs from 'fs';

const BASE = process.env.ACC_BASE || 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const TOKEN_FILE = process.env.ACC_TOKEN_FILE || '/workspace/aec/outputs/acc-token.txt';
const REPORT_FILE = process.env.ACC_REPORT || '/workspace/aec/outputs/acc-l1-report.json';
const TOKEN = fs.readFileSync(TOKEN_FILE, 'utf8').trim();

// 21 个核心页面（来自验收标准第三部分 + 第五部分）
const PAGES = [
  { g: '产品域', name: '商品分析', path: '/amazon/sale/listing', title: '' },
  { g: '产品域', name: '商品搜索', path: '/amazon/listing/catalog', title: '' },
  { g: '销售域', name: '订单列表', path: '/amazon/sale/order/list', title: '' },
  { g: '销售域', name: '今日订单', path: '/amazon/sale/order/today', title: '' },
  { g: '销售域', name: '退货订单', path: '/amazon/sale/order/refund', title: '' },
  { g: '销售域', name: '移除订单', path: '/amazon/sale/order/remove', title: '' },
  { g: '销售域', name: '手动订单', path: '/amazon/sale/order/fulfillment', title: '' },
  { g: '广告域', name: '广告统计', path: '/amazon/a/summary', title: '' },
  { g: '广告域', name: '广告规则', path: '/amazon/a/rules', title: '' },
  { g: '财务域', name: '利润报表', path: '/finance/profitReport', title: '' },
  { g: '财务域', name: '账期SKU', path: '/finance/settlementsku', title: '' },
  { g: '财务域', name: '店铺利润', path: '/finance/profitGroup', title: '' },
  { g: '库存域', name: 'FBA库存', path: '/amazon/inventory/fba', title: '' },
  { g: '财务域', name: 'FBA费用', path: '/amazon/report/fbafee', title: '' },
  { g: '设置域', name: '店铺授权', path: '/amazon/storeAuth', title: '' },
  { g: 'AI域', name: 'AI问答', path: '/sys/ai/chat', title: '' },
  { g: 'AI域', name: 'AI模型配置', path: '/sys/ai/settings', title: '' },
  { g: 'AI域', name: 'AI技能中心', path: '/sys/ai/skills', title: '' },
  { g: 'AI域', name: 'AI运行历史', path: '/sys/ai/history', title: '' },
  { g: 'AI域', name: '选品研究', path: '/sys/ai/research', title: '' },
  { g: 'AI域', name: 'MCP服务配置', path: '/sys/ai/mcp', title: '' },
];

const API_RE = /\/(api|erp|admin|amazon|amazonadv|finance|quote|gen|ai)\//i;
const SQL_RE = /Unknown column|SQLSyntaxErrorException|SQLGrammarException|BadSqlGrammar|NullPointerException|bad SQL grammar|doesn't exist|Table .* not found|ambiguous/i;
const FATAL_JS_RE = /is not a function|TypeError|ReferenceError|Cannot read propert|Cannot set propert|undefined is not|null is not/i;

async function newToken() {
  const b = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
  const c = await b.newContext();
  const p = await c.newPage();
  await p.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 25000 }); await sleep(1000);
  try { await p.locator('button.mc-login-fab').click({ timeout: 2500 }); await sleep(600); } catch (_) {}
  await p.locator('input').nth(0).fill('1'); await p.locator('input').nth(1).fill('1');
  await p.locator('button.tt-submit').click({ timeout: 5000 }); await sleep(2800);
  const sid = await p.evaluate(() => localStorage.getItem('jsessionid'));
  await b.close();
  if (sid) fs.writeFileSync(TOKEN_FILE, sid);
  return sid;
}

async function main() {
  let token = TOKEN;
  const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
  let ctx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  await ctx.addInitScript((t) => { localStorage.setItem('jsessionid', t); localStorage.setItem('jsessiontime', String(Date.now())); }, token);

  async function probe(pg) {
    const page = await ctx.newPage();
    const jsErrors = [], apiErrors = [], api4xx = [];
    const api = { total: 0, ok: 0, fail: 0, c4xx: 0 };
    page.on('console', m => { if (m.type() === 'error') jsErrors.push(m.text().slice(0, 200)); });
    page.on('pageerror', e => jsErrors.push('PAGEERROR: ' + e.message.slice(0, 200)));
    page.on('response', async (resp) => {
      try {
        const u = resp.url(); if (!API_RE.test(u)) return;
        api.total++; const st = resp.status();
        if (st >= 400) {
          api.fail++;
          let body = ''; try { body = (await resp.text()).slice(0, 300); } catch (_) {}
          const entry = `HTTP_${st} ${u.replace(BASE, '').slice(0, 140)} :: ${body}`;
          if (st >= 400 && st < 500) { api.c4xx++; api4xx.push(entry); }
          apiErrors.push(entry);
          return;
        }
        api.ok++;
        const ct = resp.headers()['content-type'] || '';
        if (ct.includes('json')) {
          try { const txt = (await resp.text()).slice(0, 800); if (SQL_RE.test(txt)) apiErrors.push(`SQLERR ${u.replace(BASE, '').slice(0,140)} :: ${txt.slice(0, 300)}`); } catch (_) {}
        }
      } catch (_) {}
    });
    let status = 0, finalUrl = '', cls = 'OK';
    let dom = { textLen: 0, snippet: '', tableRows: 0, hasEmptyState: false, interactives: 0 };
    try {
      const resp = await page.goto(BASE + pg.path, { waitUntil: 'domcontentloaded', timeout: 20000 });
      status = resp ? resp.status() : 0;
      try { await page.waitForLoadState('networkidle', { timeout: 6000 }); } catch (_) {}
      await sleep(2200);
      finalUrl = page.url().replace(BASE, '');
      dom = await page.evaluate(() => {
        const bodyText = (document.body?.innerText || '').replace(/\s+/g, ' ');
        return {
          textLen: bodyText.replace(/\s/g, '').length,
          snippet: bodyText.slice(0, 180),
          tableRows: document.querySelectorAll('.el-table__body tbody tr, .el-table__row, tbody tr').length,
          hasEmptyState: /暂无数据|没有数据|无数据|暂无内容|暂无记录|空空如也|No Data/i.test(bodyText),
          interactives: document.querySelectorAll('button, .el-button, input, select, .el-input, a[href]').length,
        };
      });
      const jsFatal = jsErrors.filter(e => FATAL_JS_RE.test(e));
      if (/ssologin|\/login/i.test(finalUrl)) cls = 'REDIRECT_LOGIN';
      else if ((finalUrl === '/home' || finalUrl === '/') && pg.path !== '/') cls = 'FELL_BACK_HOME';
      else if (status >= 400) cls = 'HTTP_' + status;
      else if (dom.textLen < 20) cls = 'BLANK';
      else if (/页面不存在|资源不存在|^404$/i.test(dom.snippet.slice(0, 30))) cls = 'NOT_FOUND_TEXT';
      else if (/账户异常|无权限访问|无权限/i.test(dom.snippet.slice(0, 120))) cls = 'NO_PERMISSION';
      else if (apiErrors.some(e => e.startsWith('SQLERR'))) cls = 'SQL_ERROR';
      else if (apiErrors.some(e => /HTTP_5/.test(e))) cls = 'API_5XX';
      else if (api4xx.length > 0) cls = 'API_4XX';
      else if (jsFatal.length > 0) cls = 'FATAL_JS_ERROR';
      else cls = 'OK';
    } catch (e) { cls = 'TIMEOUT_OR_NAV_ERR'; dom.snippet = e.message.slice(0, 140); }
    await page.close();
    return { ...pg, status, finalUrl, class: cls, dom, api, apiErrors: apiErrors.slice(0, 5), jsErrors: jsErrors.slice(0, 5) };
  }

  const results = [];
  for (let i = 0; i < PAGES.length; i++) {
    let r = await probe(PAGES[i]);
    if (['REDIRECT_LOGIN', 'BLANK', 'FELL_BACK_HOME'].includes(r.class)) {
      console.log(`  ↻ ${r.class} 会话过期，重新登录: ${PAGES[i].name}`);
      token = await newToken();
      await ctx.close();
      ctx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
      await ctx.addInitScript((t) => { localStorage.setItem('jsessionid', t); localStorage.setItem('jsessiontime', String(Date.now())); }, token);
      r = await probe(PAGES[i]);
    }
    results.push(r);
    const mark = r.class === 'OK' ? '✓' : '✗';
    const d = r.dom;
    console.log(`[${i + 1}/${PAGES.length}] ${mark} ${r.class.padEnd(16)} ${r.name.padEnd(10)} ${r.path.padEnd(36)} 行=${String(d.tableRows).padStart(3)} 空态=${d.hasEmptyState ? 'Y' : 'N'} 接口=${r.api.ok}/${r.api.total}`);
    if (r.class !== 'OK') {
      if (r.apiErrors.length) console.log('      API:', r.apiErrors[0].slice(0, 180));
      if (r.jsErrors.length) console.log('      JS :', r.jsErrors[0].slice(0, 180));
    }
  }
  await browser.close();

  const summary = {};
  results.forEach(r => summary[r.class] = (summary[r.class] || 0) + 1);
  fs.writeFileSync(REPORT_FILE, JSON.stringify({ generatedAt: new Date().toISOString(), total: results.length, summary, results }, null, 2));
  console.log('\n=== L1 汇总 ===', JSON.stringify(summary));
  console.log('报告:', REPORT_FILE);
}
main().catch(e => { console.error('FATAL:', e.message); process.exit(2); });
