#!/usr/bin/env node
// 同步落地页数据展示实测（前端入口被官网覆盖，用API登录注入localStorage+cookie绕过UI登录）
import { chromium } from 'playwright';
import fs from 'fs';
import path from 'path';

const BASE = 'http://43.143.28.153:8080';
const CACHE = '/root/.codebuddy/artifact/2f8a7d30-9c21-4f0b-1d80-2d3885ae1000/static_full';
const OUT = '/workspace/aec/outputs/page-data-verify-20261129.json';
const sleep = ms => new Promise(r => setTimeout(r, ms));

const PAGES = [
  ['/amazon/sale/order/list','订单列表'],
  ['/amazon/sale/order/today','今日订单'],
  ['/amazon/sale/order/fulfillment','履约订单'],
  ['/amazon/sale/order/refund','退款订单'],
  ['/amazon/listing/catalog','商品目录'],
  ['/amazon/listing/analysis','商品分析'],
  ['/amazon/inventory/fba','FBA库存'],
  ['/amazon/inventory/fba_today','今日FBA库存'],
  ['/amazon/sale/listing','在售商品'],
  ['/amazon/report/fbafee','FBA费用报表'],
  ['/amazon/report/storage','仓储费报表'],
  ['/amazon/report/pageview','流量报表'],
  ['/amazon/report/reimbursements','赔偿报表'],
  ['/amazon/finance/account','财务账户'],
  ['/amazon/product/customs','海关申报'],
];

const browser = await chromium.launch({ headless:true, executablePath:'/usr/bin/chromium', args:['--no-sandbox','--disable-dev-shm-usage','--no-proxy-server'] });
const ctx = await browser.newContext({ viewport:{width:1366,height:768} });
await ctx.route('**/static/**', async route => {
  const u = new URL(route.request().url());
  const fp = path.join(CACHE, u.pathname.replace(/^\//,''));
  if (fs.existsSync(fp)) {
    const ext = path.extname(fp);
    const ct = ext==='.js'?'application/javascript':(ext==='.css'?'text/css':(ext==='.png'?'image/png':(ext==='.jpg'||ext==='.jpeg')?'image/jpeg':(ext==='.svg'?'image/svg+xml':'application/octet-stream')));
    await route.fulfill({status:200,contentType:ct,body:fs.readFileSync(fp)});
  } else await route.continue();
});
const lr = await fetch(BASE+'/admin/api/v1/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({account:'1',password:'1'})});
const sid = ((await lr.json()).data||{}).session || '';
console.log('[login] sid_len=', sid.length);
if (!sid) { await browser.close(); process.exit(2); }
await ctx.addInitScript((s)=>{
  try{ localStorage.setItem('jsessionid',s); localStorage.setItem('logintype','1'); localStorage.setItem('jsessiontime',String(Date.now())); }catch(e){}
  const of=window.fetch; window.fetch=function(u,o){o=o||{};o.headers=o.headers||{};try{if(o.headers instanceof Headers)o.headers.set('jsessionid',s);else o.headers['jsessionid']=s;}catch(e){}return of.apply(this,arguments);};
  const oo=XMLHttpRequest.prototype.open; XMLHttpRequest.prototype.open=function(m,u){try{this.setRequestHeader('jsessionid',s)}catch(e){};return oo.apply(this,arguments);};
}, sid);
await ctx.addCookies([{name:'jsessionid',value:sid,url:BASE}]);

const results=[];
for (const [url,name] of PAGES) {
  const page = await ctx.newPage();
  const dataApis = {};
  page.on('response', async resp => {
    try {
      const u = resp.url();
      if (!/\/(api|admin|amazon|erp|finance)\//i.test(u)) return;
      if (/menus|users\/|notify|dict|region|marketplace|log|getEnable|findbindlist|permission/i.test(u)) return;
      const ct = resp.headers()['content-type']||'';
      if (!ct.includes('json')) return;
      const j = await resp.json();
      const d = j.data;
      let cnt = 0;
      if (Array.isArray(d)) cnt=d.length;
      else if (d && Array.isArray(d.records)) cnt=d.records.length;
      else if (d && Array.isArray(d.list)) cnt=d.list.length;
      else if (d && Array.isArray(d.rows)) cnt=d.rows.length;
      else if (d && typeof d==='object') cnt=Object.keys(d).length;
      if (cnt>0) dataApis[u.replace(BASE,'').split('?')[0]] = cnt;
    } catch(e){}
  });
  let finalUrl='', textLen=0, rows=0, empty=false, snippet='', title='';
  try {
    await page.goto(BASE+url,{waitUntil:'domcontentloaded',timeout:30000});
    await sleep(6000);
    finalUrl = page.url().replace(BASE,'');
    title = await page.title()||'';
    const body = (await page.evaluate(()=>document.body?.innerText||'')).replace(/\s+/g,' ');
    textLen = body.replace(/\s/g,'').length;
    snippet = body.slice(0,200);
    empty = body.includes('暂无数据') || body.includes('没有数据');
    rows = await page.locator('.el-table__body-wrapper tbody tr, table tbody tr').count();
  } catch(e){ snippet='ERR:'+e.message.slice(0,80); }
  const fellBack = finalUrl==='/home'||finalUrl==='/';
  const dataCount = Object.values(dataApis).reduce((a,b)=>a+b,0);
  let cls;
  if (fellBack) cls='FELL_BACK_HOME';
  else if (textLen<20) cls='BLANK';
  else if (rows>0 || dataCount>0) cls='DATA_VISIBLE';
  else if (empty) cls='EMPTY_STATE';
  else cls='NO_DATA_API';
  results.push({url,name,title,finalUrl,textLen,rows,empty,cls,dataApis,snippet});
  console.log(`[${cls}] ${name} | rows=${rows} dataApis=${JSON.stringify(dataApis).slice(0,140)}`);
  await page.close();
}
await browser.close();
fs.writeFileSync(OUT,JSON.stringify({time:new Date().toISOString(),summary:results.reduce((a,r)=>{a[r.cls]=(a[r.cls]||0)+1;return a},{}),results},null,2));
console.log('[saved]',OUT);
