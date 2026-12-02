import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext();
const page=await ctx.newPage();
const hits=[];
page.on('response',async r=>{
  const u=r.url();
  if(/api/.test(u)&&!/\.js|\.css/.test(u)){
    try{const t=await r.text();if(t.includes('动态')||t.includes('竝'))hits.push({url:u,hasBad:t.includes('竝'),ctx:t.slice(Math.max(0,t.indexOf('竝')-60),t.indexOf('竝')+60),len:t.length});}catch(e){}
  }
});
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(800);
await page.locator('button.mc-login-fab').click();await sleep(500);
await page.locator('input[placeholder="Account"]').fill('1');
await page.locator('input[placeholder="Password"]').fill('1');
await page.locator('button.tt-submit').click();await sleep(2000);
await page.locator('li').filter({hasText:/^广告$/}).first().click({timeout:8000}).catch(()=>{});
await sleep(800);
await page.locator('a').filter({hasText:'广告管理'}).first().click({timeout:8000}).catch(()=>{});
await sleep(3000);
console.log('含动态/竝的接口响应:',JSON.stringify(hits.slice(0,10),null,2));
await browser.close();
