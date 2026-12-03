#!/usr/bin/env node
// 最终验收：补数+部署后，逐页确认数据可读、图表正常（非NaN/非空白）
import { chromium } from 'playwright';
import fs from 'fs';
import path from 'path';
const BASE='http://43.143.28.153:8080';
const CACHE='/root/.codebuddy/artifact/2f8a7d30-9c21-4f0b-1d80-2d3885ae1000/static_full';
const OUT='/workspace/aec/outputs/final-acceptance-20261129.json';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const PAGES=[
  ['/amazon/sale/order/list','订单列表','orderid'],
  ['/amazon/sale/order/today','今日订单','订单金额'],
  ['/amazon/sale/order/refund','退款订单概览','退货数量'],
  ['/amazon/listing/analysis','商品分析','ASIN'],
  ['/amazon/inventory/fba','FBA库存','FBA-'],
  ['/amazon/sale/listing','在售商品','ASIN'],
  ['/amazon/report/storage','仓储费报表','仓储费'],
  ['/amazon/report/pageview','流量报表','访问次数'],
  ['/amazon/report/reimbursements','赔偿报表','报销原因'],
];
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage','--no-proxy-server']});
const ctx=await browser.newContext({viewport:{width:1600,height:900}});
await ctx.route('**/static/**',async route=>{
  const u=new URL(route.request().url());
  const fp=path.join(CACHE,u.pathname.replace(/^\//,''));
  if(fs.existsSync(fp)){
    const ext=path.extname(fp);
    const ct=ext==='.js'?'application/javascript':(ext==='.css'?'text/css':(ext==='.png'?'image/png':(ext==='.svg'?'image/svg+xml':'application/octet-stream')));
    await route.fulfill({status:200,contentType:ct,body:fs.readFileSync(fp)});
  }else await route.continue();
});
const lr=await fetch(BASE+'/admin/api/v1/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({account:'1',password:'1'})});
const sid=((await lr.json()).data||{}).session||'';
if(!sid){console.log('LOGIN FAILED');process.exit(2);}
await ctx.addInitScript((s)=>{
  try{localStorage.setItem('jsessionid',s);localStorage.setItem('logintype','1');localStorage.setItem('jsessiontime',String(Date.now()));}catch(e){}
  const of=window.fetch;window.fetch=function(u,o){o=o||{};o.headers=o.headers||{};try{if(o.headers instanceof Headers)o.headers.set('jsessionid',s);else o.headers['jsessionid']=s;}catch(e){}return of.apply(this,arguments);};
  const oo=XMLHttpRequest.prototype.open;XMLHttpRequest.prototype.open=function(m,u){try{this.setRequestHeader('jsessionid',s)}catch(e){};return oo.apply(this,arguments);};
},sid);
await ctx.addCookies([{name:'jsessionid',value:sid,url:BASE}]);

const results=[];
for(const [url,name,marker] of PAGES){
  const page=await ctx.newPage();
  const dataApis={};
  page.on('response',async resp=>{
    try{
      const u=resp.url();
      if(!/\/(api|admin|amazon|erp|finance)\//i.test(u))return;
      if(/menus|users\/|notify|dict|region|marketplace|log|getEnable|findbindlist|permission/i.test(u))return;
      const ct=resp.headers()['content-type']||'';
      if(!ct.includes('json'))return;
      const j=await resp.json();const d=j.data;let cnt=0;
      if(Array.isArray(d))cnt=d.length;
      else if(d&&Array.isArray(d.records))cnt=d.records.length;
      else if(d&&Array.isArray(d.rows))cnt=d.rows.length;
      else if(d&&typeof d==='object')cnt=Object.keys(d).length;
      if(cnt>0)dataApis[u.replace(BASE,'').split('?')[0]]=cnt;
    }catch(e){}
  });
  try{
    await page.goto(BASE+url,{waitUntil:'domcontentloaded',timeout:30000});
    await sleep(6500);
    const info=await page.evaluate(()=>{
      const body=(document.body?.innerText||'').replace(/\s+/g,' ');
      const canvases=[...document.querySelectorAll('canvas')].filter(c=>(c.offsetWidth||c.offsetHeight));
      return {textLen:body.replace(/\s/g,'').length, nan:/NaN|Infinity|\$NaN/.test(body),
        hasEmpty:body.includes('暂无数据')||body.includes('总计：0 条'),
        canvas:canvases.length, sample:body.slice(0,300)};
    });
    const dataCount=Object.values(dataApis).reduce((a,b)=>a+b,0);
    results.push({name,url,...info,dataApis,dataCount});
    console.log(`[${name}] dataCount=${dataCount} canvas=${info.canvas} NaN=${info.nan} empty=${info.hasEmpty}`);
  }catch(e){results.push({name,url,error:e.message});console.log(`[${name}] ERR ${e.message.slice(0,60)}`);}
  await page.close();
}
await browser.close();
fs.writeFileSync(OUT,JSON.stringify({time:new Date().toISOString(),results},null,2));
console.log('[saved]',OUT);
