import { chromium } from 'playwright';
const BASE = 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
const ctx = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
const page = await ctx.newPage();

const out = { steps: [], errors: [] };
try {
  await page.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 30000 });
  await sleep(2500);
  out.steps.push({ step: 'login-page', url: page.url() });

  // 登录：落地页需先点浮动登录按钮，再填 Account/Password
  await page.locator('button.mc-login-fab').click().catch(() => {});
  await sleep(1200);
  await page.locator('input[placeholder="Account"]').fill('1').catch(() => {});
  await page.locator('input[placeholder="Password"]').fill('1').catch(() => {});
  await page.locator('button.tt-submit').click().catch(() => {});
  await sleep(3500);
  out.steps.push({ step: 'after-login', url: page.url(), title: await page.title() });

  // 查找 AI模型配置 菜单
  const menuFound = await page.evaluate(() => {
    const txt = document.body?.innerText || '';
    return { hasMenu: txt.includes('AI模型配置'), hasSkills: txt.includes('AI技能中心') };
  });
  out.steps.push({ step: 'menu-check', ...menuFound });

  // 直接导航到配置路由
  page.on('console', m => { if (m.type() === 'error') out.errors.push('console: ' + m.text().slice(0, 200)); });
  page.on('pageerror', e => out.errors.push('pageerror: ' + String(e).slice(0, 200)));
  await page.goto(BASE + '/sys/ai/settings', { waitUntil: 'domcontentloaded', timeout: 30000 });
  await sleep(6000);
  const pageCheck = await page.evaluate(() => {
    const txt = (document.body?.innerText || '').replace(/\s+/g, ' ');
    return {
      url: location.href,
      hasTitle: txt.includes('AI 模型配置'),
      hasEndpoint: txt.includes('endpoint') || txt.includes('接口协议'),
      hasSaveBtn: [...document.querySelectorAll('button')].some(b => b.innerText.includes('保存配置')),
      hasProbeBtn: [...document.querySelectorAll('button')].some(b => b.innerText.includes('测试连通')),
      bodySnippet: txt.slice(0, 500)
    };
  });
  out.steps.push({ step: 'settings-page', ...pageCheck });
  await page.screenshot({ path: '/workspace/aec/outputs/ai-settings-ui.png' });
} catch (e) {
  out.errors.push(String(e));
} finally {
  console.log(JSON.stringify(out, null, 2));
  await browser.close();
}
