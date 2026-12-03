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
let latest=[];
page.on('response',async r=>{if(r.url().includes('productInfo/productList')){try{const j=await r.json();latest=j?.data?.records||[];}catch(e){}}});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(2000);

// 搜索类型切到 ASIN
try{
  const sel=page.locator('.input-with-select .el-select').first();
  await sel.click();await sleep(400);
  await page.locator('.el-select-dropdown__item',{hasText:'ASIN'}).last().click();await sleep(400);
}catch(e){console.log('切ASIN失败',e.message);}
// 输入ASIN
const inp=page.locator('input[placeholder="请输入"]').first();
await inp.fill('B0714D86CB');
await inp.press('Enter');
await sleep(3000);
console.log('搜索后API记录',latest.length);
for(const r of latest){
  console.log(r.sku,'| asin=',r.asin,'| image=',r.image,'| price=',r.price,'| openDate=',r.opendate);
}
await page.screenshot({path:'/workspace/aec/outputs/image-search-asin.png'});
await browser.close();
