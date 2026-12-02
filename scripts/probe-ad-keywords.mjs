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
await sleep(1000);
await lp.locator('a').filter({ hasText: '广告管理' }).first().click({ timeout: 8000 }).catch(()=>{});
await sleep(2500);

async function dump(label) {
  const texts = await lp.evaluate(() => {
    const out = new Set();
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    let n;
    while ((n = walker.nextNode())) {
      const t = (n.textContent || '').trim();
      if (t && /[\u4e00-\u9fff]/.test(t) && t.length < 100) out.add(t);
    }
    return [...out];
  });
  console.log(`=== ${label} ===`);
  texts.filter(t=>/匹配|竞价|型|词|类/.test(t)).forEach(t => console.log(t));
  fs.writeFileSync(`outputs/ad-kw-${label}.json`, JSON.stringify(texts,null,2));
}
await dump('initial');

// 点击可能含关键词的tab/链接
for (const kw of ['关键词','商品推广','手动','自动','广告组']) {
  try {
    const loc = lp.locator(`text=${kw}`).first();
    if (await loc.count()) { await loc.click({timeout:4000}); await sleep(1800); console.log('clicked',kw); }
  } catch(e){}
}
await dump('afterclick');
await lp.screenshot({ path: 'outputs/ad-keywords.png' });
await browser.close();
