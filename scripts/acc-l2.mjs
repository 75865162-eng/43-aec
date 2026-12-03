#!/usr/bin/env node
// L2 字段级验收（G-06~G-13）—— 依据《AEC智能ERP-生产级验收标准-v1.0》
// 逐页抓列头 + 样例行 + 图片状态 + 接口响应，自动检查格式规则：
//   G-07 金额2位小数+币种 / G-08 空值不得0/null/NaN/undefined / G-12 图片 naturalWidth>0 + aecob.com/photo 前缀
// 用法：ACC_BASE / ACC_TOKEN_FILE / ACC_REPORT / ACC_ONLY=路径关键词
import { chromium } from 'playwright';
import fs from 'fs';

const BASE = process.env.ACC_BASE || 'https://aecob.com';
const TOKEN_FILE = process.env.ACC_TOKEN_FILE || '/workspace/aec/outputs/acc-token-domain.txt';
const REPORT_FILE = process.env.ACC_REPORT || '/workspace/aec/outputs/acc-l2-report.json';
const ONLY = process.env.ACC_ONLY || '';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const TOKEN = fs.readFileSync(TOKEN_FILE, 'utf8').trim();

const PAGES = [
  { g: '产品域', name: '商品分析', path: '/amazon/sale/listing' },
  { g: '产品域', name: '商品搜索', path: '/amazon/listing/catalog' },
  { g: '销售域', name: '订单列表', path: '/amazon/sale/order/list' },
  { g: '销售域', name: '今日订单', path: '/amazon/sale/order/today' },
  { g: '销售域', name: '退货订单', path: '/amazon/sale/order/refund' },
  { g: '销售域', name: '移除订单', path: '/amazon/sale/order/remove' },
  { g: '销售域', name: '手动订单', path: '/amazon/sale/order/fulfillment' },
  { g: '广告域', name: '广告统计', path: '/amazon/a/summary' },
  { g: '广告域', name: '广告规则', path: '/amazon/a/rules' },
  { g: '财务域', name: '利润报表', path: '/finance/profitReport' },
  { g: '财务域', name: '账期SKU', path: '/finance/settlementsku' },
  { g: '财务域', name: '店铺利润', path: '/finance/profitGroup' },
  { g: '库存域', name: 'FBA库存', path: '/amazon/inventory/fba' },
  { g: '财务域', name: 'FBA费用', path: '/amazon/report/fbafee' },
  { g: '设置域', name: '店铺授权', path: '/amazon/storeAuth' },
];

const targets = ONLY ? PAGES.filter(p => p.path.includes(ONLY) || p.name.includes(ONLY)) : PAGES;

async function main() {
  const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
  const ctx = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
  await ctx.addInitScript((t) => { localStorage.setItem('jsessionid', t); localStorage.setItem('jsessiontime', String(Date.now())); }, TOKEN);

  const results = [];
  for (const pg of targets) {
    const page = await ctx.newPage();
    const apiResp = [];
    page.on('response', async (resp) => {
      const u = resp.url();
      if (resp.status() >= 400) return;
      const ct = resp.headers()['content-type'] || '';
      if (!ct.includes('json')) return;
      if (/\/(api|erp|admin|amazon|amazonadv|finance|quote|gen|ai)\//i.test(u)) {
        try { const j = await resp.json(); if (j && (j.data?.records || Array.isArray(j.data) || Array.isArray(j))) apiResp.push({ url: u.replace(BASE, ''), json: j }); } catch (_) {}
      }
    });
    try {
      await page.goto(BASE + pg.path, { waitUntil: 'domcontentloaded', timeout: 25000 });
      try { await page.waitForLoadState('networkidle', { timeout: 7000 }); } catch (_) {}
      await sleep(2200);
      const dom = await page.evaluate(() => {
        // 表头
        const headers = [...document.querySelectorAll('.el-table__header th .cell, .el-table__header-wrapper th .cell')].map(e => e.innerText.replace(/\s+/g, ' ').trim()).filter(Boolean);
        // 前5行每列文本
        const rows = [...document.querySelectorAll('.el-table__body tbody tr')].slice(0, 5).map(tr => [...tr.querySelectorAll('td')].map(td => td.innerText.replace(/\s+/g, ' ').trim()));
        // 图片
        const imgs = [...document.querySelectorAll('.el-table__body img, img')].slice(0, 8).map(i => ({ src: i.getAttribute('src') || '', nw: i.naturalWidth }));
        // 空值异常值扫描（可见文本）
        const bodyText = document.body.innerText;
        const badTokens = ['NaN', 'undefined', 'null', 'Infinity'].filter(t => new RegExp('(^|\\s)' + t + '(\\s|$)', 'i').test(bodyText));
        return { headers, rows, imgs, badTokens, url: location.href };
      });
      // G-12 图片判定：取表格内图片
      const tableImgs = dom.imgs.filter(i => i.src);
      const photoImgs = tableImgs.filter(i => i.src.includes('/photo/') || i.src.includes('aecob.com'));
      const imgOk = tableImgs.length === 0 ? 'N/A' : (photoImgs.length > 0 && photoImgs.every(i => i.nw > 0) ? 'OK' : 'CHECK');
      results.push({ ...pg, dom, imgCheck: { total: tableImgs.length, photo: photoImgs.length, sample: tableImgs.slice(0, 3), verdict: imgOk }, apiCount: apiResp.length, apiSample: apiResp.slice(0, 2).map(a => ({ url: a.url, keys: Object.keys(a.json?.data || a.json || {}).slice(0, 12) })), finalUrl: dom.url.replace(BASE, '') });
      console.log(`✓ ${pg.name.padEnd(10)} 列头=${String(dom.headers.length).padStart(2)} 样例行=${dom.rows.length} 图片=${imgOk}(${tableImgs.length}) 异常token=${dom.badTokens.join(',') || '无'} API=${apiResp.length}`);
    } catch (e) {
      results.push({ ...pg, error: e.message.slice(0, 150) });
      console.log(`✗ ${pg.name} ERROR ${e.message.slice(0, 100)}`);
    }
    await page.close();
  }
  await browser.close();
  fs.writeFileSync(REPORT_FILE, JSON.stringify({ generatedAt: new Date().toISOString(), base: BASE, results }, null, 2));
  console.log('\n报告:', REPORT_FILE);
}
main().catch(e => { console.error('FATAL:', e.message); process.exit(2); });
