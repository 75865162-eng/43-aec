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
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
await sleep(1500);
// 通过前端会话调用补图接口，limit=5 美国站（当前仅剩无供体的缺图）
const res=await page.evaluate(async(BASE)=>{
  const url=BASE+'/amazon/api/v1/report/product/productImageFill/fill?marketplaceid=ATVPDKIKX0DER&limit=5';
  const r=await fetch(url,{credentials:'same-origin'});
  let txt='';try{txt=await r.text();}catch(e){}
  return {status:r.status,body:txt.slice(0,2000)};
},BASE);
console.log('补图接口响应:',JSON.stringify(res,null,2));
await browser.close();
