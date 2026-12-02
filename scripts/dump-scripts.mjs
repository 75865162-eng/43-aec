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
await sleep(2500);
// 当前document的script src
const scripts=await page.evaluate(()=>[...document.querySelectorAll('script[src]')].map(s=>s.src));
console.log('当前document scripts:',JSON.stringify(scripts));
// 磁盘index.html内容(通过fetch)
const idx=await page.evaluate(async()=>{const r=await fetch('/index.html?t='+Date.now());return (await r.text()).slice(0,900);});
console.log('fetch index.html:',idx);
await browser.close();
