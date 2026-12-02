import { chromium } from 'playwright';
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
await page.goto(BASE + '/amazon/sale/listing', { waitUntil: 'domcontentloaded', timeout: 25000 });
try { await page.waitForLoadState('networkidle', { timeout: 10000 }); } catch (e) {}
await sleep(2500);
const info = await page.evaluate(() => {
  const pag = document.querySelector('.el-pagination');
  const sizes = document.querySelector('.el-pagination__sizes');
  const total = document.querySelector('.el-pagination__total');
  const rows = document.querySelectorAll('.el-table__body tbody tr').length;
  return {
    paginationText: pag?.innerText.replace(/\s+/g,' '),
    sizesText: sizes?.innerText,
    totalText: total?.innerText,
    rowsPerPage: rows,
    selects: [...document.querySelectorAll('.el-select')].map(s=>s.innerText.replace(/\s+/g,' ').trim()).filter(Boolean).slice(-5)
  };
});
console.log(JSON.stringify(info, null, 2));
await browser.close();
