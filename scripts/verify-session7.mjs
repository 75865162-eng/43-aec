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
let pl=null;
page.on('response',async r=>{if(r.url().includes('productInfo/productList')){try{pl=await r.json();}catch(e){}}});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(3500);
const recs=pl?.data?.records||[];
const withSessions=recs.filter(r=>(r.sessions||0)>0);
console.log('本页商品数',recs.length,'有7日访问量',withSessions.length);
console.log('样例(SKU/ASIN/7日访问量/转化率):');
withSessions.slice(0,8).forEach(r=>console.log(' ',r.sku,'|',r.asin,'| sessions=',r.sessions,'| rate=',r.sessionrate));
// 页面DOM文本验证
const dom=await page.evaluate(()=>{
  return [...document.querySelectorAll('.el-table__body tbody tr')].slice(0,20).map(tr=>{
    const t=tr.innerText.replace(/\s+/g,' ');
    const m=t.match(/7日访问量\|转化率\s*(\S+)\s*\|\s*(\S+)/);
    return m?{sessions:m[1],rate:m[2]}:null;
  }).filter(Boolean);
});
console.log('页面DOM 7日访问量样例:',JSON.stringify(dom.slice(0,8)));
fs.writeFileSync('/workspace/aec/outputs/verify-session7-apis.json',JSON.stringify(pl,null,2));
await browser.close();
