import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
// 全新无缓存context
const ctx=await browser.newContext({bypassCSP:true});
const page=await ctx.newPage();
await page.route('**/*',r=>r.continue()); // 不缓存
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(800);
await page.locator('button.mc-login-fab').click();await sleep(500);
await page.locator('input[placeholder="Account"]').fill('1');
await page.locator('input[placeholder="Password"]').fill('1');
await page.locator('button.tt-submit').click();await sleep(2000);
await page.locator('li').filter({hasText:/^广告$/}).first().click({timeout:8000}).catch(()=>{});
await sleep(800);
await page.locator('a').filter({hasText:'广告管理'}).first().click({timeout:8000}).catch(()=>{});
await sleep(2500);
const dom=await page.evaluate(()=>{
  const out=[];const w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);let n;
  while((n=w.nextNode())){const t=(n.textContent||'').trim();if(t.includes('竝')||t.includes('竞')){
    out.push({text:t,code:[...t].slice(0,4).map(c=>c.charCodeAt(0).toString(16))});}}
  return out;
});
console.log('无缓存DOM竞/竝:',JSON.stringify(dom,null,2));
await browser.close();
