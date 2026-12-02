import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext();
const page=await ctx.newPage();
const jsurls=[];
page.on('response',r=>{const u=r.url();if(/bidding_tactics_sp/.test(u))jsurls.push({u,status:r.status(),ct:r.headers()['content-type']});});
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(1000);
await page.locator('button.mc-login-fab').click();await sleep(600);
await page.locator('input[placeholder="Account"]').fill('1');
await page.locator('input[placeholder="Password"]').fill('1');
await page.locator('button.tt-submit').click();await sleep(2500);
await page.locator('li').filter({hasText:/^广告$/}).first().click({timeout:8000}).catch(()=>{});
await sleep(800);
await page.locator('a').filter({hasText:'广告管理'}).first().click({timeout:8000}).catch(()=>{});
await sleep(2500);
console.log('bidding_tactics JS URLs:',JSON.stringify(jsurls,null,2));
// 列出所有static js url样本
const all=[];page.on('request',r=>{if(/\.js(\?|$)/.test(r.url()))all.push(r.url());});
console.log('DOM竞/竝:');
const dom=await page.evaluate(()=>{
  const out=[];const w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);let n;
  while((n=w.nextNode())){const t=n.textContent||'';if(t.includes('竝')||(t.includes('竞'))){const p=n.parentElement;out.push({text:t.trim(),tag:p?.tagName,html:p?.outerHTML.slice(0,160)});}}
  return out;
});
console.log(JSON.stringify(dom,null,2).slice(0,2000));
await browser.close();
