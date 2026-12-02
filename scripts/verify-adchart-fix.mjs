import { chromium } from 'playwright';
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

// 进入一个页面确保登录态 cookie 建立
await lp.goto(BASE + '/', { waitUntil: 'domcontentloaded', timeout: 25000 }); await sleep(1500);

const cases = [
  { campaignType: 'SP', profileid: '3185923362548154', groupid: '102184196314759643', marketplaceid: 'ATVPDKIKX0DER', fromDate: '2026-11-20', endDate: '2026-11-28', bytime: 'Daily', searchlist: 'sum(impressions) impressions', paralist: 'impressions' },
  { campaignType: 'SP', profileid: '3185923362548154', groupid: '102184196314759643', marketplaceid: 'ATVPDKIKX0DER', fromDate: '2026-11-20', endDate: '2026-11-28', bytime: 'Weekly', searchlist: 'sum(impressions) impressions', paralist: 'impressions' },
  { campaignType: 'ALL', profileid: '229558089416725', groupid: '102184196314759643', marketplaceid: 'A2EUQ1WTGCTBG2', fromDate: '2026-11-20', endDate: '2026-11-28', bytime: 'Daily', searchlist: 'sum(impressions) impressions', paralist: 'impressions' },
];

for (const c of cases) {
  const res = await lp.evaluate(async (body) => {
    const r = await fetch('/amazonadv/api/v1/advAdgroupManager/getAdGroupChart', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
    });
    const text = await r.text();
    let json = null; try { json = JSON.parse(text); } catch (e) {}
    return { status: r.status, text: text.slice(0, 600), code: json?.code, has1055: /1055|only_full_group_by|SQLSyntaxError/i.test(text), dataKeys: json?.data ? Object.keys(json.data) : null };
  }, c);
  console.log(`\n=== ${c.campaignType}/${c.bytime} profile=${c.profileid} ===`);
  console.log('HTTP', res.status, 'code', res.code, 'has1055=', res.has1055, 'dataKeys=', res.dataKeys);
  console.log('body:', res.text);
}

await browser.close();
