import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1680,height:1050}});
const lp=await ctx.newPage();
await lp.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(1200);
try{await lp.locator('button.mc-login-fab').click({timeout:3000});await sleep(600);}catch(e){}
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click();await sleep(3000);
await lp.close();

const page=await ctx.newPage();
const apiCalls=[];
page.on('request',async r=>{if(r.url().includes('getWarehouse')){try{apiCalls.push({url:r.url(),method:r.method(),post:r.postData()});}catch(e){}}});
const errs=[];
page.on('console',m=>{if(m.type()==='error')errs.push(m.text().slice(0,200));});
page.on('response',async r=>{if(r.url().includes('getWarehouse')){let t='';try{t=await r.text();}catch(e){};if(t.includes('ambiguous')||r.status()>=400)errs.push('[resp] '+r.status()+' '+t.slice(0,300));}});

await page.goto(BASE+'/amazon/inventory/fba',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:12000});}catch(e){}
await sleep(2500);
await page.screenshot({path:'/workspace/aec/outputs/fba-layout-initial.png',fullPage:true});
console.log('=== 初始 API 调用 ===');
apiCalls.slice(0,3).forEach(c=>console.log(c.method,c.url.slice(0,180),'| post:',(c.post||'').slice(0,200)));
console.log('=== 初始控制台/响应错误 ===',errs.length);errs.slice(0,5).forEach(e=>console.log(e));

// 点"产品信息"列排序（prop=name）触发歧义
console.log('\n=== 尝试点击产品信息列排序 ===');
try{
  const th=page.locator('th .cell', {hasText:'产品信息'}).first();
  await th.click({timeout:4000}); await sleep(2000);
  apiCalls.length=0; errs.length=0;
  await page.screenshot({path:'/workspace/aec/outputs/fba-layout-after-sort.png',fullPage:true});
  console.log('排序后 API 调用:');apiCalls.slice(0,2).forEach(c=>console.log(c.method,c.url.slice(0,200),'| post:',(c.post||'').slice(0,250)));
  console.log('排序后错误:',errs.length);errs.slice(0,4).forEach(e=>console.log(e));
}catch(e){console.log('点排序失败:',e.message.slice(0,200));}

await browser.close();
