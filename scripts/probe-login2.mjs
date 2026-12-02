import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
const page=await ctx.newPage();
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});
await sleep(1500);
await page.locator('button.mc-login-fab').click();
await sleep(1500);
console.log('URL after click=',page.url());
const info=await page.evaluate(()=>({
  inputs:[...document.querySelectorAll('input')].map(i=>({type:i.type,ph:i.placeholder,id:i.id,name:i.name,cls:i.className.slice(0,50)})),
  buttons:[...document.querySelectorAll('button')].map(b=>({txt:b.innerText.trim().slice(0,24),cls:b.className.slice(0,60)})),
  bodyText:(document.body?.innerText||'').replace(/\s+/g,' ').slice(-500),
  dialogs:[...document.querySelectorAll('.el-dialog,.el-overlay,[role=dialog]')].map(d=>({cls:d.className.slice(0,50),txt:d.innerText.replace(/\s+/g,' ').slice(0,200)}))
}));
console.log(JSON.stringify(info,null,2));
await browser.close();
