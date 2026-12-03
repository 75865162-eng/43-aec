import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
// login
const lp=await ctx.newPage();
await lp.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});
await sleep(1200);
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
  apis.push({url:u.replace(BASE,''),status:resp.status(),len:txt.length,method:resp.request().method(),body:txt.slice(0,2500)});
});
await page.goto(BASE+'/amazon/listing/catalog',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:8000});}catch(e){}
await sleep(2500);
const dom=await page.evaluate(()=>({
  selects:[...document.querySelectorAll('.el-select')].map((s,i)=>({i,txt:s.innerText.replace(/\s+/g,' ').slice(0,60)})),
  inputs:[...document.querySelectorAll('input')].map((x,i)=>({i,ph:x.placeholder,val:x.value})).slice(0,30),
  buttons:[...document.querySelectorAll('button')].map((b,i)=>({i,txt:b.innerText.trim().slice(0,16)})).filter(b=>b.txt),
  tableHead:[...document.querySelectorAll('.el-table__header th .cell')].map(x=>x.innerText.trim()),
}));
console.log('DOM=',JSON.stringify(dom,null,2));
// dump the getMarketByGroup response
const mk=apis.find(a=>a.url.includes('getMarketByGroup'));
console.log('MARKET=',mk?mk.body.slice(0,2000):'none');
fs.writeFileSync('/workspace/aec/outputs/probe-catalog2-apis.json',JSON.stringify(apis,null,2));
await browser.close();
