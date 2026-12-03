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
page.on('response',async r=>{if(r.url().includes('productInfo/productList')){try{const j=await r.json();if(j?.data?.records?.length)latest=j.data.records;}catch(e){}}});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(2000);
// 用SKU搜索（默认searchtype=sku），输入完整SKU
const inp=page.locator('input[placeholder="请输入"]').first();
await inp.fill('XW-9PCZ-8NJ0');await sleep(600);
await inp.press('Enter');await sleep(3000);
console.log('API记录',latest.length);
latest.forEach(r=>console.log(' ',r.sku,'| image=',r.image,'| asin=',r.asin));
// DOM图片img src
const imgs=await page.evaluate(()=>[...document.querySelectorAll('.el-table__body tbody tr')].map(tr=>{
  const skuEl=tr.querySelector('.font-bold.font-medium span, .font-bold.font-medium');
  const img=tr.querySelector('img');
  return {sku:skuEl?.innerText.trim(),src:img?.getAttribute('src'),w:img?.naturalWidth};
}));
console.log('DOM图片:',JSON.stringify(imgs.slice(0,3)));
await page.screenshot({path:'/workspace/aec/outputs/image-fill-single-verify.png'});
await browser.close();
