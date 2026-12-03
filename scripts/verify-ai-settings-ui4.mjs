import { chromium } from 'playwright';
const BASE = 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
const ctx = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
const page = await ctx.newPage();
const out = { steps: [], errors: [], failed: [] };
page.on('pageerror', e => out.errors.push('pageerror: ' + String(e).slice(0, 300)));
page.on('console', m => { if (m.type() === 'error') out.errors.push('console: ' + m.text().slice(0, 300)); });
page.on('requestfailed', r => out.failed.push(r.url().slice(0, 120) + ' :: ' + (r.failure()?.errorText || '')));
try {
  await page.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 30000 });
  await sleep(1500);
  await page.locator('button.mc-login-fab').click().catch(() => {});
  await sleep(1000);
  await page.locator('input[placeholder="Account"]').fill('1').catch(() => {});
  await page.locator('input[placeholder="Password"]').fill('1').catch(() => {});
  await page.locator('button.tt-submit').click().catch(() => {});
  await sleep(3500);
  await page.getByText('产品', { exact: true }).first().click().catch(() => {});
  await sleep(1200);
  await page.getByText('AI模型配置', { exact: true }).first().click().catch(() => {});
  await sleep(6000);

  // 检查 iframe
  const frames = page.frames().map(f => ({ url: f.url().slice(0, 150), name: f.name() }));
  out.steps.push({ step: 'frames', frames });

  // 遍历 iframe 查找表单
  for (const f of page.frames()) {
    try {
      const r = await f.evaluate(() => {
        const txt = (document.body?.innerText || '').replace(/\s+/g, ' ');
        return {
          url: location.href,
          hasTitle: txt.includes('AI 模型配置'),
          hasSave: [...document.querySelectorAll('button')].some(b => b.innerText.includes('保存配置')),
          hasProbe: [...document.querySelectorAll('button')].some(b => b.innerText.includes('测试连通')),
          inputs: [...document.querySelectorAll('input')].map(i => i.placeholder).slice(0, 10),
          body: txt.slice(0, 400)
        };
      });
      if (r.hasTitle || r.hasSave || r.inputs.length) out.steps.push({ step: 'frame-content', ...r });
    } catch (e) { /* 跨域 iframe 跳过 */ }
  }
  await page.screenshot({ path: '/workspace/aec/outputs/ai-settings-ui4.png' });
} catch (e) { out.errors.push(String(e)); }
finally { console.log(JSON.stringify(out, null, 2)); await browser.close(); }
