import { chromium } from 'playwright';
const BASE = 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
const ctx = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
const page = await ctx.newPage();
const out = { steps: [], errors: [] };
page.on('pageerror', e => out.errors.push('pageerror: ' + String(e).slice(0, 300)));
try {
  await page.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 30000 });
  await sleep(1500);
  await page.locator('button.mc-login-fab').click().catch(() => {});
  await sleep(1000);
  await page.locator('input[placeholder="Account"]').fill('1').catch(() => {});
  await page.locator('input[placeholder="Password"]').fill('1').catch(() => {});
  await page.locator('button.tt-submit').click().catch(() => {});
  await sleep(8000);

  // 点左侧"产品"图标，展开子菜单（工具/AI模型配置挂在产品下）
  const prodIcon = page.getByText('产品', { exact: true }).first();
  if (await prodIcon.count()) { await prodIcon.click().catch(() => {}); await sleep(1500); }
  out.steps.push({ step: 'after-prod-click', url: page.url(), body: (await page.evaluate(() => (document.body?.innerText||'').replace(/\s+/g,' '))).slice(0,400) });

  // 在展开的菜单里找"工具"分组，再点"AI模型配置"
  const toolText = page.getByText('工具', { exact: true }).first();
  if (await toolText.count()) { await toolText.click().catch(() => {}); await sleep(1200); }
  out.steps.push({ step: 'after-tool-click', body: (await page.evaluate(() => (document.body?.innerText||'').replace(/\s+/g,' '))).slice(-400) });
  const cfgText = page.getByText('AI模型配置', { exact: true }).first();
  if (await cfgText.count()) { await cfgText.click().catch(() => {}); await sleep(3500); }
  out.steps.push({ step: 'after-cfg-click', url: page.url() });

  const check = await page.evaluate(() => {
    const txt = (document.body?.innerText || '').replace(/\s+/g, ' ');
    return {
      hasTitle: txt.includes('AI 模型配置') || txt.includes('AI模型配置'),
      hasSaveBtn: [...document.querySelectorAll('button')].some(b => b.innerText.includes('保存配置')),
      hasProbeBtn: [...document.querySelectorAll('button')].some(b => b.innerText.includes('测试连通')),
      inputs: [...document.querySelectorAll('input')].map(i => i.placeholder).slice(-8),
      bodyTail: txt.slice(-500)
    };
  });
  out.steps.push({ step: 'final', ...check });
  await page.screenshot({ path: '/workspace/aec/outputs/ai-settings-ui3.png' });
} catch (e) { out.errors.push(String(e)); }
finally { console.log(JSON.stringify(out, null, 2)); await browser.close(); }
