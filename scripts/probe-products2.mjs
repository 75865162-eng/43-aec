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
let productList=null;
page.on('response',async resp=>{
  if(resp.url().includes('productInfo/productList')){
    try{productList=await resp.json();}catch(e){console.log('parse err',e.message);}
  }
});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(4000);
console.log('productList captured=',!!productList);
if(productList){
  fs.writeFileSync('/workspace/aec/outputs/productList-full.json',JSON.stringify(productList,null,2));
  console.log('code=',productList.code,'msg=',productList.msg);
  const d=productList.data;
  if(d){
    console.log('data keys=',Object.keys(d));
    for(const k of Object.keys(d)){
      if(Array.isArray(d[k])) console.log('  array',k,'len',d[k].length);
      else console.log('  ',k,'=',JSON.stringify(d[k]).slice(0,100));
    }
  }
}
await browser.close();
