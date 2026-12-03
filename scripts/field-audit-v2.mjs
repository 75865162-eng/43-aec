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
let reqTpl = null;
page.on('request', r => {
  if (r.url().includes('productInfo/productList')) {
    try { reqTpl = r.postDataJSON?.() || JSON.parse(r.postData()); } catch(e){}
  }
});
await page.goto(BASE + '/amazon/sale/listing', { waitUntil: 'domcontentloaded', timeout: 25000 });
try { await page.waitForLoadState('networkidle', { timeout: 10000 }); } catch (e) {}
await sleep(2000);
console.log('请求模板:', JSON.stringify(reqTpl));

// 页面内 fetch 拉全量 API（7页×100）
const allApi = await page.evaluate(async ({ tpl, BASE }) => {
  const out = {};
  for (let p = 1; p <= 8; p++) {
    const body = { ...tpl, pagesize: 100, currentpage: p, loadType: 'refreshTable' };
    const res = await fetch(BASE + '/amazon/api/v1/report/product/productInfo/productList', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body), credentials: 'same-origin'
    });
    const j = await res.json();
    const recs = j?.data?.records || [];
    recs.forEach(r => { out[r.sku] = r; });
    if (recs.length < 100) break;
  }
  return out;
}, { tpl: reqTpl, BASE });
console.log('API全量记录:', Object.keys(allApi).length);

// 设每页100
try {
  await page.locator('.el-pagination__sizes .el-select').first().click(); await sleep(400);
  await page.locator('.el-select-dropdown__item', { hasText: '100条/页' }).last().click(); await sleep(3000);
} catch(e){ console.log('设置每页失败', e.message); }

// 抓 DOM 行：SKU 用DOM选择器精确提取
function parseRow(rowObj) {
  const t4 = (rowObj.c4||'').replace(/\s+/g,' ');
  const g = (re) => { const m = t4.match(re); return m ? m[1] : null; };
  return {
    dom_sku: rowObj.sku,
    dom_asin: rowObj.asin,
    dom_price: rowObj.price,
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
      await page.locator('.el-pagination .btn-next').click(); await sleep(2600);
    } catch(e){ console.log('翻页',p,'失败',e.message); }
  }
  const rows = await page.evaluate(() => [...document.querySelectorAll('.el-table__body tbody tr')].map(tr => {
    const c = [...tr.querySelectorAll('td')];
    const c4 = c[4]?.innerText.replace(/\s+/g,' ').trim() || '';
    const c2 = c[2];
    const skuEl = c2?.querySelector('.font-bold.font-medium span, .font-bold.font-medium') ;
    const sku = skuEl?.innerText.trim() || '';
    const asinEl = c2?.querySelector('a.el-link__inner, .el-link__inner');
    const asin = asinEl?.innerText.trim() || '';
    const priceTxt = c[3]?.innerText.replace(/\s+/g,' ').trim() || '';
    const pm = priceTxt.match(/\$\s*([\d,.]+)/);
    return { sku, asin, price: pm?pm[1]:null, c4 };
  }));
  rows.forEach(r => allRows.push(parseRow(r)));
  console.log('页', p, 'DOM行', rows.length, '样例SKU', rows[0]?.sku, '| sessions样例', rows.find(r=>/7日访问量/.test(r.c4))?.c4.match(/7日访问量\|转化率\s+(\S+)\s*\|\s*(\S+)/)?.slice(1,3));
}

const norm = v => { if (v==null) return '-'; const s=String(v).trim(); if (s===''||s==='-'||s==='-%') return '-'; return s; };
const num = v => { const n=parseFloat(String(v).replace(/[,%$]/g,'')); return isNaN(n)?null:n; };
const ratePct = v => { if (v==null||v==='') return '0%'; const n=typeof v==='number'?v:parseFloat(v); return (Math.round(n*10000)/100)+'%'; };

const fields = [
  { key:'sku', dom:'dom_sku', api:'sku', type:'str' },
  { key:'asin', dom:'dom_asin', api:'asin', type:'str' },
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
const summary = {}; const mismatches = [];
fields.forEach(f => summary[f.key] = { total:0, match:0, mismatch:0, apiNull:0 });
let matchedRecs=0, noRec=0;
allRows.forEach(row => {
  const rec = allApi[row.dom_sku];
  if (!rec) { noRec++; return; }
  matchedRecs++;
  fields.forEach(f => {
    const s = summary[f.key]; s.total++;
    const dv = row[f.dom], av = rec[f.api];
    let exp, got, ok;
    if (f.type==='str') { exp=norm(av); got=norm(dv); ok=exp===got; }
    else if (f.type==='num') { const an=num(av), dn=num(dv); exp=an; got=dn; ok=(an===null&&dn===null)||(an===dn); }
    else if (f.type==='rate') { exp=ratePct(av); got=norm(dv); ok=(exp===got); }
    else if (f.type==='pct') { const an=num(av); exp=an==null?'-%':an+'%'; got=norm(dv); ok=(exp===got); }
    if ((f.type==='num') && av==null) s.apiNull++;
    if (ok) s.match++; else { s.mismatch++; if (mismatches.length<300) mismatches.push({ sku:row.dom_sku, field:f.key, dom:dv, api:av, expect:exp, got }); }
  });
});
const out = { generatedAt:new Date().toISOString(), totalRowsParsed:allRows.length, apiRecords:Object.keys(allApi).length, matchedRecs, noRec, summary, mismatches, sampleRows:allRows.slice(0,3) };
fs.writeFileSync('/workspace/aec/outputs/field-audit-v2.json', JSON.stringify(out, null, 2));
console.log('\n===== 逐字段核对结果 =====');
console.log('DOM解析行', allRows.length, '| API记录', Object.keys(allApi).length, '| 匹配到记录', matchedRecs, '| 未匹配', noRec);
Object.entries(summary).forEach(([k,v]) => console.log(`${k.padEnd(34)} 总${String(v.total).padStart(3)} 匹配${String(v.match).padStart(3)} 不匹配${String(v.mismatch).padStart(3)} apiNull${String(v.apiNull).padStart(3)}`));
console.log('\n不匹配样例(前25):');
mismatches.slice(0,25).forEach(m=>console.log(' ',m.sku,'|',m.field,'| DOM=',m.dom,'| API=',m.api,'| exp=',m.expect,'got=',m.got));
await browser.close();
console.log('DONE');
