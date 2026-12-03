import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1680,height:1050}});
const page=await ctx.newPage();
const pageErrors=[],failedReq=[],resp502=[];
page.on('pageerror',e=>pageErrors.push(e.message.slice(0,300)));
page.on('requestfailed',r=>failedReq.push(r.url().slice(0,150)+' | '+r.failure()?.errorText));
page.on('response',r=>{if(r.status()>=500)resp502.push(r.status()+' '+r.url().slice(0,150));});

await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(1500);
console.log('=== login 页 URL ===',page.url());
console.log('login 页 title:',await page.title());
// 检查登录页是否是 ERP 登录（有 mc-login-fab）
console.log('mc-login-fab 存在:',await page.locator('button.mc-login-fab').count());
try{await page.locator('button.mc-login-fab').click({timeout:3000});await sleep(500);}catch(e){}
const acc=page.locator('input[placeholder="Account"]');
console.log('Account 输入框:',await acc.count());
if(await acc.count()){
  await acc.fill('1');
  await page.locator('input[placeholder="Password"]').fill('1');
  await page.locator('button.tt-submit').click();await sleep(3500);
}
console.log('=== 登录后 URL ===',page.url());
console.log('登录后 title:',await page.title());
await page.screenshot({path:'/workspace/aec/outputs/fba-login-after.png',fullPage:false});

// 导航到 FBA 库存
await page.goto(BASE+'/amazon/inventory/fba',{waitUntil:'domcontentloaded',timeout:25000});await sleep(3000);
console.log('=== FBA 页 URL ===',page.url());
console.log('FBA 页 title:',await page.title());
console.log('body 文本前200:',(await page.locator('body').innerText()).slice(0,200).replace(/\n/g,' | '));
await page.screenshot({path:'/workspace/aec/outputs/fba-page-v2.png',fullPage:false});

console.log('\n=== pageerror ===',pageErrors.length);pageErrors.slice(0,8).forEach(e=>console.log(' ',e));
console.log('=== requestfailed ===',failedReq.length);failedReq.slice(0,8).forEach(e=>console.log(' ',e));
console.log('=== 5xx responses ===',resp502.length);resp502.slice(0,8).forEach(e=>console.log(' ',e));
await browser.close();
