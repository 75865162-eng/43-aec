import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext();
const page=await ctx.newPage();
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(800);
await page.locator('button.mc-login-fab').click();await sleep(500);
await page.locator('input[placeholder="Account"]').fill('1');
await page.locator('input[placeholder="Password"]').fill('1');
await page.locator('button.tt-submit').click();await sleep(2000);
await page.locator('li').filter({hasText:/^广告$/}).first().click({timeout:8000}).catch(()=>{});
await sleep(800);
await page.locator('a').filter({hasText:'广告管理'}).first().click({timeout:8000}).catch(()=>{});
await sleep(3000);
const r=await page.evaluate(()=>{
  const out=[];
  const w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);let n;
  while((n=w.nextNode())){
    const t=n.textContent||'';
    if(t.includes('竝')||t.includes('态竝')||t.includes('竞')){
      const cps=[...t.trim()].slice(0,5).map(c=>'U+'+c.codePointAt(0).toString(16).toUpperCase());
      out.push({text:t.trim(),cps,html:n.parentElement?.outerHTML.slice(0,120)});
    }
  }
  return out;
});
console.log(JSON.stringify(r,null,2));
// 同时用CDP获取DOM节点文本原始值
await browser.close();
