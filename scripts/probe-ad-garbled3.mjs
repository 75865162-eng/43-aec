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
await lp.locator('button.tt-submit').click(); await sleep(3500);
await lp.locator('li').filter({ hasText: /^广告$/ }).first().click({ timeout: 8000 }).catch(()=>{});
await sleep(1200);
await lp.locator('a').filter({ hasText: '广告管理' }).first().click({ timeout: 8000 }).catch(e=>console.log('click fail',e.message.slice(0,80)));
await sleep(3000);
console.log('URL=', lp.url());

async function dump(page, label) {
  const texts = await page.evaluate(() => {
    const out = new Set();
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    let n;
    while ((n = walker.nextNode())) {
      const t = (n.textContent || '').trim();
      if (t && /[\u4e00-\u9fff]/.test(t) && t.length < 150) out.add(t);
    }
    return [...out];
  });
  fs.writeFileSync(`outputs/ad-${label}.json`, JSON.stringify(texts, null, 2));
  console.log(`=== ${label}: ${texts.length}条 ===`);
  texts.forEach(t => console.log(t));
  return texts;
}
await dump(lp, 'admanage-main');
// 截图
await lp.screenshot({ path: 'outputs/ad-manage-main.png', fullPage: false });
await browser.close();
