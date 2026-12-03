import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
const lp=await ctx.newPage();
await lp.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});
await sleep(1200);
await lp.locator('button.mc-login-fab').click();
await sleep(1000);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click();
await sleep(4000);
const sid=await lp.evaluate(()=>localStorage.getItem('jsessionid'));
console.log('LOGIN url=',lp.url(),' sid=',sid?sid.slice(0,16):'NULL');
await lp.close();
if(!sid){console.log('LOGIN FAILED');await browser.close();process.exit(2);}

const page=await ctx.newPage();
const apis=[];
page.on('response',async resp=>{
  const u=resp.url();
  if(!/\/(api|erp|admin|amazon)\//i.test(u)) return;
  const ct=resp.headers()['content-type']||'';
  if(!ct.includes('json')) return;
  let txt=''; try{txt=await resp.text();}catch(e){}
  apis.push({url:u.replace(BASE,''),status:resp.status(),len:txt.length,body:txt.slice(0,1200)});
});
await page.goto(BASE+'/amazon/listing/catalog',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:8000});}catch(e){}
await sleep(3500);
console.log('PAGE final=',page.url());
console.log('BODY snippet=',(await page.evaluate(()=>(document.body?.innerText||'').replace(/\s+/g,' ').slice(0,600))));
console.log('TABLE rows=',await page.evaluate(()=>document.querySelectorAll('.el-table__body tbody tr, .el-table__row, tbody tr').length));
console.log('=== API CALLS ===');
apis.forEach((a,i)=>console.log(`[${i}] ${a.status} ${a.url} len=${a.len}`));
fs.writeFileSync('/workspace/aec/outputs/probe-catalog-apis.json',JSON.stringify(apis,null,2));
await browser.close();
