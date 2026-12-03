import { chromium } from 'playwright';
const BASE = 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
const ctx = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
const page = await ctx.newPage();
const out = { steps: [], errors: [] };
page.on('pageerror', e => out.errors.push('pageerror: ' + String(e).slice(0, 300)));
page.on('console', m => { if (m.type() === 'error') out.errors.push('console: ' + m.text().slice(0, 300)); });
try {
  await page.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 30000 });
  await sleep(1500);
  await page.locator('button.mc-login-fab').click().catch(() => {});
  await sleep(1000);
  await page.locator('input[placeholder="Account"]').fill('1').catch(() => {});
  await page.locator('input[placeholder="Password"]').fill('1').catch(() => {});
  await page.locator('button.tt-submit').click().catch(() => {});
  await sleep(3500);
  out.steps.push({ step: 'login', url: page.url() });

  // 找"工具"或"AI模型配置"菜单元素，尝试点击
  const before = await page.evaluate(() => {
    const els = [...document.querySelectorAll('*')].filter(e => e.children.length === 0 && /AI模型配置|工具/.test(e.textContent || ''));
    return els.slice(0, 10).map(e => ({ tag: e.tagName, text: (e.textContent || '').trim().slice(0, 30), cls: (e.className || '').toString().slice(0, 60) }));
  });
  out.steps.push({ step: 'menu-elements', before });

  // 尝试点击 AI模型配置
  const target = page.getByText('AI模型配置', { exact: true }).first();
  if (await target.count()) {
    await target.click().catch(e => out.errors.push('click: ' + String(e).slice(0, 200)));
    await sleep(4000);
  }
  out.steps.push({ step: 'after-menu-click', url: page.url() });

  const check = await page.evaluate(() => {
    const txt = (document.body?.innerText || '').replace(/\s+/g, ' ');
    return {
      hasTitle: txt.includes('AI 模型配置') || txt.includes('AI模型配置'),
      hasSaveBtn: [...document.querySelectorAll('button')].some(b => b.innerText.includes('保存配置')),
      hasProbeBtn: [...document.querySelectorAll('button')].some(b => b.innerText.includes('测试连通')),
      bodyTail: txt.slice(-600)
    };
  });
  out.steps.push({ step: 'final', ...check });
  await page.screenshot({ path: '/workspace/aec/outputs/ai-settings-ui2.png' });
} catch (e) { out.errors.push(String(e)); }
finally { console.log(JSON.stringify(out, null, 2)); await browser.close(); }
