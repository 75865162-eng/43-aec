import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
const page=await ctx.newPage();
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});
await sleep(2000);
console.log('URL=',page.url());
console.log('TITLE=',await page.title());
const info=await page.evaluate(()=>({
  inputs:[...document.querySelectorAll('input')].map(i=>({type:i.type,ph:i.placeholder,id:i.id,name:i.name})),
  buttons:[...document.querySelectorAll('button')].map(b=>({txt:b.innerText.trim().slice(0,20),cls:b.className.slice(0,60)})),
  bodyText:(document.body?.innerText||'').replace(/\s+/g,' ').slice(0,600),
  links:[...document.querySelectorAll('a')].map(a=>({t:a.innerText.trim().slice(0,20),href:a.getAttribute('href')})).slice(0,20)
}));
console.log(JSON.stringify(info,null,2));
await page.screenshot({path:'/workspace/aec/outputs/login-page.png'});
await browser.close();
