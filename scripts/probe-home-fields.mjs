import { chromium } from 'playwright';
import fs from 'fs';
const BASE = 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
const ctx = await browser.newContext({ viewport: { width: 1680, height: 1050 } });

// 登录
const lp = await ctx.newPage();
await lp.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 25000 }); await sleep(1200);
await lp.locator('button.mc-login-fab').click(); await sleep(800);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click(); await sleep(3500);
console.log('LOGIN url=', lp.url());
await lp.close();

// 抓取页面：捕获所有 XHR 响应 URL
async function probe(path, label) {
  const page = await ctx.newPage();
  const apis = [];
  page.on('response', async r => {
    const u = r.url();
    if (/\/(api|erp|admin|amazon)\//i.test(u) && !/\.(js|css|png|jpg|svg|woff)/i.test(u)) {
      apis.push({ url: u.replace(BASE, ''), status: r.status() });
    }
  });
  await page.goto(BASE + path, { waitUntil: 'domcontentloaded', timeout: 25000 });
  try { await page.waitForLoadState('networkidle', { timeout: 8000 }); } catch (e) {}
  await sleep(2500);
  const title = await page.title();
  const bodyText = (await page.evaluate(() => document.body.innerText)).replace(/\s+/g, ' ').slice(0, 1500);
  // 表头
  const headers = await page.evaluate(() => [...document.querySelectorAll('.el-table__header th, table thead th, .ant-table-thead th')].map(th => th.innerText.replace(/\s+/g, ' ').trim()).filter(Boolean));
  // 菜单文本
  const menu = await page.evaluate(() => [...document.querySelectorAll('.el-menu-item, .el-submenu__title, [class*=menu] span')].map(e => e.innerText.trim()).filter(Boolean).slice(0, 60));
  console.log('\n===== ' + label + ' (' + path + ') =====');
  console.log('URL:', page.url(), '| title:', title);
  console.log('BODY:', bodyText);
  console.log('HEADERS(' + headers.length + '):', JSON.stringify(headers));
  console.log('MENU:', JSON.stringify([...new Set(menu)]));
  console.log('APIS(' + apis.length + '):');
  apis.slice(0, 40).forEach(a => console.log('  ', a.status, a.url));
  await page.screenshot({ path: '/workspace/aec/outputs/home-' + label + '.png', fullPage: false });
  await page.close();
  return { title, bodyText, headers, menu, apis };
}

const home = await probe('/', 'home');
const listing = await probe('/amazon/sale/listing', 'listing');
fs.writeFileSync('/workspace/aec/outputs/home-fields-probe.json', JSON.stringify({ home, listing }, null, 2));
await browser.close();
console.log('\nDONE');
