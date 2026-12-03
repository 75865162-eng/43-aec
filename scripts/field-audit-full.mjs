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
let apiBySku = {};
let lastPageRecords = [];
page.on('response', async r => {
  if (r.url().includes('productInfo/productList')) {
    try { const j = await r.json(); const recs = j?.data?.records||[]; lastPageRecords = recs; recs.forEach(rec => { apiBySku[rec.sku] = rec; }); } catch(e){}
  }
});
await page.goto(BASE + '/amazon/sale/listing', { waitUntil: 'domcontentloaded', timeout: 25000 });
try { await page.waitForLoadState('networkidle', { timeout: 10000 }); } catch (e) {}
await sleep(2000);

// 设置每页100
try {
  await page.locator('.el-pagination__sizes .el-select').first().click(); await sleep(400);
  await page.locator('.el-select-dropdown__item', { hasText: '100条/页' }).last().click(); await sleep(3000);
} catch(e){ console.log('设置每页失败', e.message); }

// 解析单行 cell 文本为字段
function parseRow(cell2, cell4) {
  const t2 = (cell2||'').replace(/\s+/g,' ');
  const t4 = (cell4||'').replace(/\s+/g,' ');
  const g = (re) => { const m = t4.match(re); return m ? m[1] : null; };
  // 产品信息 cell
  const skuM = t2.match(/(?:SKU:|本地SKU[:：])?\s*([A-Z0-9]{2}-[A-Z0-9]{3}-[A-Z0-9]{3,4})/);
  const asinM = t2.match(/ASIN:\s*([A-Z0-9]{10})/);
  const parentM = t2.match(/ParentASIN:?\s*([A-Z0-9]{10})/);
  const openM = t2.match(/上架日期：?([\d-]{8,10})/);
  const siteM = t2.match(/站点：?(\S+\s*-\s*\S+)/);
  const priceM = t2.match(/\$\s*([\d,.]+)/);
  return {
    dom_sku: skuM?.[1]||null, dom_asin: asinM?.[1]||null, dom_parent: parentM?.[1]||null,
    dom_open: openM?.[1]||null, dom_site: siteM?.[1]||null, dom_price: priceM?.[1]||null,
    dom_avgSalesDay: g(/日均销量\s+(\S+)/),
    dom_rank: g(/销量排名\s+(\S+)/),
    dom_sumweek: g(/7天销量\s+(\S+)/),
    dom_sales30: g(/30日销量\|退货\s+(\S+)/),
    dom_sessions: g(/7日访问量\|转化率\s+(\S+)\s*\|/),
    dom_rate: g(/7日访问量\|转化率\s+\S+\s*\|\s*(\S+)/),
    dom_buybox: g(/购物车比例\s+(\S+)/),
    dom_stock: g(/可售库存\s+(\S+)/),
    dom_days: g(/可售天数\s+(\S+)/)
  };
}

const allRows = [];
const pageCount = 7;
for (let p = 1; p <= pageCount; p++) {
  if (p > 1) {
    try {
      await page.locator('.el-pagination .el-pager li').filter({ hasText: String(p) }).first().click();
      await sleep(2500);
    } catch(e){ console.log('翻页',p,'失败',e.message); }
  }
  const rows = await page.evaluate(() => [...document.querySelectorAll('.el-table__body tbody tr')].map(tr => {
    const c = [...tr.querySelectorAll('td')].map(td => td.innerText.replace(/\s+/g,' ').trim());
    return { c2: c[2]||'', c4: c[4]||'' };
  }));
  rows.forEach(r => allRows.push(parseRow(r.c2, r.c4)));
  console.log('页', p, 'DOM行', rows.length, 'API累计', Object.keys(apiBySku).length);
}

// 比对
const norm = v => { if (v==null) return '-'; const s=String(v).trim(); if (s===''||s==='-'||s==='-%') return '-'; return s; };
const num = v => { const n=parseFloat(String(v).replace(/[,%$]/g,'')); return isNaN(n)?null:n; };
const ratePct = v => { if (v==null) return '0%'; const n=typeof v==='number'?v:parseFloat(v); return (Math.round(n*10000)/100)+'%'; };

const fields = [
  { key:'sku', dom:'dom_sku', api:'sku', type:'str' },
  { key:'asin', dom:'dom_asin', api:'asin', type:'str' },
  { key:'parentAsin', dom:'dom_parent', api:'parentAsin', type:'str' },
  { key:'opendate', dom:'dom_open', api:'opendate', type:'str' },
  { key:'price(售价)', dom:'dom_price', api:'changeprice', type:'num' },
  { key:'averageSalesDay(日均销量)', dom:'dom_avgSalesDay', api:'averageSalesDay', type:'num' },
  { key:'rank(销量排名)', dom:'dom_rank', api:'rank', type:'str' },
  { key:'sumweek(7天销量)', dom:'dom_sumweek', api:'sumweek', type:'num' },
  { key:'sales15(30日销量)', dom:'dom_sales30', api:'sales15', type:'num' },
  { key:'sessions(7日访问量)', dom:'dom_sessions', api:'sessions', type:'num' },
  { key:'sessionrate(转化率)', dom:'dom_rate', api:'sessionrate', type:'rate' },
  { key:'buybox(购物车比例)', dom:'dom_buybox', api:'buybox', type:'pct' },
  { key:'afnFulfillableQuantity(可售库存)', dom:'dom_stock', api:'afnFulfillableQuantity', type:'num' },
  { key:'dayfulfilla(可售天数)', dom:'dom_days', api:'dayfulfilla', type:'num' },
];

const summary = {};
const mismatches = [];
fields.forEach(f => summary[f.key] = { total:0, match:0, mismatch:0, apiNull:0 });

allRows.forEach(row => {
  const rec = apiBySku[row.dom_sku];
  if (!rec) return;
  fields.forEach(f => {
    const s = summary[f.key]; s.total++;
    const dv = row[f.dom];
    const av = rec[f.api];
    let exp, got, ok;
    if (f.type==='str') { exp = norm(av); got = norm(dv); ok = exp===got; }
    else if (f.type==='num') { const an=num(av), dn=num(dv); exp=an; got=dn; ok=(an===dn); }
    else if (f.type==='rate') { exp=ratePct(av); got=norm(dv); ok=(exp===got); }
    else if (f.type==='pct') { const an=num(av); exp=an==null?'-%':an+'%'; got=norm(dv); ok=(exp===got); }
    if (f.type==='num' && av==null) s.apiNull++;
    if (ok) s.match++; else { s.mismatch++; if (mismatches.length<200) mismatches.push({ sku:row.dom_sku, field:f.key, dom:dv, api:av, expect:exp, got }); }
  });
});

const out = { generatedAt:new Date().toISOString(), totalRowsParsed:allRows.length, apiRecords:Object.keys(apiBySku).length, summary, mismatches };
fs.writeFileSync('/workspace/aec/outputs/field-audit-full.json', JSON.stringify(out, null, 2));
console.log('\n===== 逐字段核对结果 =====');
console.log('DOM解析行', allRows.length, '| API记录', Object.keys(apiBySku).length);
Object.entries(summary).forEach(([k,v]) => console.log(`${k.padEnd(34)} 总${String(v.total).padStart(3)} 匹配${String(v.match).padStart(3)} 不匹配${String(v.mismatch).padStart(3)} apiNull${String(v.apiNull).padStart(3)}`));
console.log('\n不匹配样例(前20):');
mismatches.slice(0,20).forEach(m=>console.log(' ',m.sku,'|',m.field,'| DOM=',m.dom,'| API=',m.api,'| expect=',m.expect,'got=',m.got));
await browser.close();
console.log('DONE');
