import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1680,height:1050}});
const lp=await ctx.newPage();
await lp.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(1200);
await lp.locator('button.mc-login-fab').click();await sleep(800);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click();await sleep(3000);
await lp.close();
const page=await ctx.newPage();
let apiBySku={};
page.on('response',async r=>{if(r.url().includes('productInfo/productList')){try{const j=await r.json();(j?.data?.records||[]).forEach(x=>apiBySku[x.sku]=x);}catch(e){}}});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(2000);
// 用ASIN搜索框定位。先探搜索框：searchtype下拉 + 输入框
console.log('当前捕获API记录',Object.keys(apiBySku).length);
for(const sku of ['MOO2','Y2H-W8P-U99','XW-9PCZ-8NJ0']){
  const rec=apiBySku[sku];
  console.log(sku,'=> image=',rec?.image,'| asin=',rec?.asin,'| openDate=',rec?.opendate,'| price=',rec?.price);
}
await browser.close();
