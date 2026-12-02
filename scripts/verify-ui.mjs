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
const findFBA=[];
page.on('response',async resp=>{
  if(resp.url().includes('findFBA')){try{findFBA.push({url:resp.url().replace(BASE,''),data:await resp.json()});}catch(e){}}
});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(3000);
// 找一个有库存的行, 读取页面"可售库存"文本
const rows=await page.evaluate(()=>{
  return [...document.querySelectorAll('.el-table__body tbody tr')].slice(0,20).map(tr=>{
    const t=tr.innerText.replace(/\s+/g,' ');
    const skuM=t.match(/([0-9A-Z]{2,}[-][0-9A-Z-]+)/);
    return t.slice(0,300);
  });
});
console.log('=== 前几行页面文本(含可售库存) ===');
rows.slice(0,4).forEach((r,i)=>console.log(`[行${i}]`,r));
// 找 V3-PLG8-83A2: 用搜索框
const inputs=await page.locator('input').all();
console.log('input count',inputs.length);
await browser.close();
