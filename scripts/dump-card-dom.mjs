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
let pl = null;
page.on('response', async r => { if (r.url().includes('productInfo/productList')) { try { pl = await r.json(); } catch (e) {} } });
await page.goto(BASE + '/amazon/sale/listing', { waitUntil: 'domcontentloaded', timeout: 25000 });
try { await page.waitForLoadState('networkidle', { timeout: 10000 }); } catch (e) {}
await sleep(3000);

// 找含 08-UIWH-TGL0 的卡片（有完整数据）与 00-UGZA-U9VA（多为-）
const target = '08-UIWH-TGL0';
const cardInfo = await page.evaluate((sku) => {
  // 列出所有可能的卡片容器 class
  const candidates = [...document.querySelectorAll('[class*=card], [class*=item], [class*=product]')];
  // 找到包含目标 SKU 文本的最小容器
  let node = null;
  const all = [...document.querySelectorAll('*')];
  for (const el of all) {
    if (el.children.length === 0) continue;
    const t = el.innerText || '';
    if (t.includes(sku) && t.includes('7日访问量') && t.length < 3000) {
      if (!node || t.length < node.innerText.length) node = el;
    }
  }
  return {
    tag: node?.tagName, cls: node?.className,
    text: node?.innerText.replace(/\s+/g, ' '),
    html: node?.outerHTML.slice(0, 20000)
  };
}, target);
console.log('CARD tag=', cardInfo.tag, 'cls=', cardInfo.cls);
console.log('CARD text=', cardInfo.text);
fs.writeFileSync('/workspace/aec/outputs/card-dom-sample.html', cardInfo.html || '');
// 保存 API 响应用于对照
fs.writeFileSync('/workspace/aec/outputs/productList-card-probe.json', JSON.stringify(pl, null, 2));
console.log('\nAPI records=', pl?.data?.records?.length, 'total=', pl?.data?.total);
const rec = pl?.data?.records?.find(r => r.sku === target);
console.log('TARGET API RECORD:', JSON.stringify(rec, null, 2));
await browser.close();
