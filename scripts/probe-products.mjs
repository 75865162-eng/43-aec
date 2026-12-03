import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
const lp=await ctx.newPage();
await lp.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000}); await sleep(1200);
await lp.locator('button.mc-login-fab').click(); await sleep(900);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click(); await sleep(3500);
await lp.close();

const page=await ctx.newPage();
const apis=[];
page.on('response',async resp=>{
  const u=resp.url();
  if(!/\/(api|erp|admin|amazon)\//i.test(u)) return;
  const ct=resp.headers()['content-type']||'';
  if(!ct.includes('json')) return;
  let txt=''; try{txt=await resp.text();}catch(e){}
  apis.push({url:u.replace(BASE,''),status:resp.status(),len:txt.length,method:resp.request().method(),body:txt.slice(0,3000)});
});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(4000);
const dom=await page.evaluate(()=>({
  body:(document.body?.innerText||'').replace(/\s+/g,' ').slice(0,700),
  rows:document.querySelectorAll('.el-table__body tbody tr').length,
  totalText:(document.body?.innerText||'').match(/共\s*\d+\s*条|总计[:：]\s*\d+/g)
}));
console.log('DOM=',JSON.stringify(dom,null,2));
console.log('=== data APIs ===');
apis.filter(a=>a.len>300).forEach((a,i)=>console.log(`[${i}] ${a.method} ${a.url} len=${a.len}`));
fs.writeFileSync('/workspace/aec/outputs/probe-products-apis.json',JSON.stringify(apis,null,2));
await browser.close();
