import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext();
const page=await ctx.newPage();
// 记录所有加载的js响应体
const bodies=[];
page.on('response',async r=>{
  if(r.url().endsWith('.js')){
    try{const t=await r.text();if(t.includes('竝')||t.includes('\\u7add')||t.includes('7add')||t.includes('fromCharCode'))bodies.push({u:r.url().split('/').pop(),hasBad:t.includes('竝'),hasEsc:t.includes('\\u7add')||t.includes('7add'),len:t.length});}catch(e){}
  }
});
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(800);
await page.locator('button.mc-login-fab').click();await sleep(500);
await page.locator('input[placeholder="Account"]').fill('1');
await page.locator('input[placeholder="Password"]').fill('1');await page.locator('button.tt-submit').click();await sleep(2000);
await page.locator('li').filter({hasText:/^广告$/}).first().click({timeout:8000}).catch(()=>{});
await sleep(800);
await page.locator('a').filter({hasText:'广告管理'}).first().click({timeout:8000}).catch(()=>{});
await sleep(3000);
console.log('serviceWorkers:',await page.evaluate(async()=>{const r=await navigator.serviceWorker?.getRegistrations?.()||[];return r.map(x=>x.scope);}));
console.log('可疑JS:',JSON.stringify(bodies.filter(b=>b.hasBad||b.hasEsc).slice(0,20),null,2));
console.log('总JS数',bodies.length);
await browser.close();
