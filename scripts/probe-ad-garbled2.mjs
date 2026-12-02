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
console.log('LOGIN url=', lp.url());

// 点击"广告"顶级菜单展开
await lp.locator('li').filter({ hasText: /^广告$/ }).first().click({ timeout: 8000 }).catch(e=>console.log('click广告fail',e.message.slice(0,80)));
await sleep(1500);

// 重新列出所有含广告的菜单
const menus = await lp.evaluate(() => {
  const out = [];
  document.querySelectorAll('a,li,span,div').forEach(el => {
    const t = (el.textContent || '').trim();
    if (t && t.length < 12 && (t.includes('广告') || t.includes('关键词') || t.includes('竞价'))) {
      const r = el.getBoundingClientRect();
      if (r.width > 0 && r.height > 0) out.push({ tag: el.tagName, text: t, cls: (el.className||'').toString().slice(0,40) });
    }
  });
  return out;
});
console.log('=== 展开后菜单 ===');
menus.forEach(m => console.log(m.tag, '|', m.text, '|', m.cls));
fs.writeFileSync('outputs/ad-menus2.json', JSON.stringify(menus, null, 2));
await browser.close();
