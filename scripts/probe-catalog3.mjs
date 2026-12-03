import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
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
  apis.push({url:u.replace(BASE,''),status:resp.status(),len:txt.length,method:resp.request().method(),body:txt.slice(0,4000)});
});
await page.goto(BASE+'/amazon/listing/catalog',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:8000});}catch(e){}
await sleep(2000);
// click 搜索
await page.locator('button').filter({hasText:'搜索'}).first().click();
await sleep(4000);
const dom=await page.evaluate(()=>({
  total:(document.body?.innerText||'').match(/总计：\s*\d+/)||[],
  tableHead:[...document.querySelectorAll('.el-table__header th .cell')].map(x=>x.innerText.trim()),
  rows:[...document.querySelectorAll('.el-table__body tbody tr')].slice(0,5).map(tr=>[...tr.querySelectorAll('td .cell')].map(x=>x.innerText.trim())),
  rowCount:document.querySelectorAll('.el-table__body tbody tr').length
}));
console.log('DOM=',JSON.stringify(dom,null,2));
console.log('=== data APIs ===');
apis.filter(a=>a.len>500).forEach((a,i)=>console.log(`[${i}] ${a.method} ${a.url} len=${a.len}`));
fs.writeFileSync('/workspace/aec/outputs/probe-catalog3-apis.json',JSON.stringify(apis,null,2));
await browser.close();
