import { chromium } from 'playwright';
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
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(3000);
const rows=await page.evaluate(()=>{
  return [...document.querySelectorAll('.el-table__body tbody tr')].slice(0,20).map(tr=>{
    const t=tr.innerText.replace(/\s+/g,' ');
    const skuM=t.match(/([0-9A-Za-z]{2,}-[0-9A-Za-z-]+)/);
    const asinM=t.match(/ASIN:\s*([A-Z0-9]{10})/);
    const invM=t.match(/可售库存\s*(\d+)/);
    const fbmM=t.match(/FBM\s*可售天数\s*(\d+)/);
    return {sku:skuM?skuM[1]:null,asin:asinM?asinM[1]:null,keShou:invM?invM[1]:null,txt:t.slice(t.indexOf('可售库存')-10,t.indexOf('可售库存')+30)};
  });
});
console.log(JSON.stringify(rows,null,2));
await browser.close();
