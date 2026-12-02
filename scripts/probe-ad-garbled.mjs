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

// 找出侧边栏所有含"广告"的可点击菜单及其路由
const menus = await lp.evaluate(() => {
  const out = [];
  document.querySelectorAll('a,li,[class*=menu]').forEach(el => {
    const t = (el.textContent || '').trim();
    if (t && t.length < 20 && (t.includes('广告') || t.includes('关键词') || t.includes('竞价'))) {
      out.push({ tag: el.tagName, text: t, href: el.getAttribute('href') || '' });
    }
  });
  return out;
});
console.log('=== 广告相关菜单 ===');
menus.forEach(m => console.log(m.tag, '|', m.text, '|', m.href));
fs.writeFileSync('outputs/ad-menus.json', JSON.stringify(menus, null, 2));

// 抓取当前页面所有中文文本节点，用于检测异常字符
async function dumpTexts(page, label) {
  const texts = await page.evaluate(() => {
    const out = new Set();
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    let n;
    while ((n = walker.nextNode())) {
      const t = (n.textContent || '').trim();
      if (t && /[\u4e00-\u9fff]/.test(t) && t.length < 120) out.add(t);
    }
    return [...out];
  });
  fs.writeFileSync(`outputs/ad-texts-${label}.json`, JSON.stringify(texts, null, 2));
  console.log(`=== ${label} 中文文本 ${texts.length} 条 ===`);
  texts.forEach(t => console.log(t));
  return texts;
}

await dumpTexts(lp, 'home');

// 尝试点击"广告管理"
try {
  const m = lp.locator('text=广告管理').first();
  await m.click({ timeout: 5000 }); await sleep(2500);
  console.log('点击广告管理后 url=', lp.url());
  await dumpTexts(lp, 'admanager');
} catch (e) { console.log('点击广告管理失败:', e.message.slice(0, 100)); }

await browser.close();
