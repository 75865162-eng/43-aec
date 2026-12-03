import { chromium } from 'playwright';
import fs from 'fs';
const BASE = 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
const ctx = await browser.newContext({ viewport: { width: 1680, height: 1050 } });
const lp = await ctx.newPage();
await lp.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 25000 }); await sleep(1200);
await lp.locator('button.mc-login-fab').click(); await sleep(800);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click(); await sleep(3000);
await lp.close();

const page = await ctx.newPage();
let apiBySku = {};
const reqParams = [];
page.on('request', r => {
  if (r.url().includes('productInfo/productList')) {
    try { const pd = r.postDataJSON?.() || (r.postData()?JSON.parse(r.postData()):{}); reqParams.push(pd); } catch(e){}
  }
});
page.on('response', async r => {
  if (r.url().includes('productInfo/productList')) {
    try { const j = await r.json(); (j?.data?.records||[]).forEach(rec => { apiBySku[rec.sku] = rec; }); } catch(e){}
  }
});
await page.goto(BASE + '/amazon/sale/listing', { waitUntil: 'domcontentloaded', timeout: 25000 });
try { await page.waitForLoadState('networkidle', { timeout: 10000 }); } catch (e) {}
await sleep(2500);

console.log('初始每页请求参数:', JSON.stringify(reqParams[0]));
console.log('初始API捕获条数:', Object.keys(apiBySku).length);

// 尝试把每页调成 100 条：点击 sizes 下拉，选含"100"的选项
let setSize = 'n/a';
try {
  const sizeBox = page.locator('.el-pagination__sizes .el-select').first();
  await sizeBox.click(); await sleep(500);
  const opts = await page.locator('.el-select-dropdown__item').allTextContents();
  console.log('每页选项:', JSON.stringify(opts));
  const target = opts.find(t => /100/.test(t)) || opts.find(t => /50/.test(t));
  if (target) {
    await page.locator('.el-select-dropdown__item', { hasText: target }).last().click();
    await sleep(3500);
    setSize = target;
  }
} catch(e) { console.log('设置每页失败:', e.message); }
console.log('设置每页:', setSize, '| 当前API捕获条数:', Object.keys(apiBySku).length, '| 请求参数:', JSON.stringify(reqParams.slice(-1)[0]));

// 抓 DOM 每行文本
const rows = await page.evaluate(() => {
  return [...document.querySelectorAll('.el-table__body tbody tr')].map(tr => {
    const cells = [...tr.querySelectorAll('td')].map(td => td.innerText.replace(/\s+/g,' ').trim());
    return { text: tr.innerText.replace(/\s+/g,' '), cells };
  });
});
console.log('DOM行数:', rows.length);
console.log('样例行:', rows[0]?.text?.slice(0,260));
fs.writeFileSync('/workspace/aec/outputs/audit-rows.json', JSON.stringify({ rows, reqParams, apiCount: Object.keys(apiBySku).length }, null, 2));
fs.writeFileSync('/workspace/aec/outputs/audit-api.json', JSON.stringify(apiBySku, null, 2));
await browser.close();
console.log('DONE');
