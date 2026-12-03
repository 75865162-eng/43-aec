import { chromium } from 'playwright';
import fs from 'fs';
const BASE='https://aecob.com';
const TOKEN=fs.readFileSync('/workspace/aec/outputs/acc-token-domain.txt','utf8').trim();
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
await ctx.addInitScript(t=>{localStorage.setItem('jsessionid',t);localStorage.setItem('jsessiontime',String(Date.now()));},TOKEN);
const page=await ctx.newPage();
const apis=[];
page.on('response',async r=>{const u=r.url();if(u.includes('/ai/api/')&&r.request().method()!=='GET'){let b='';try{b=(await r.text()).slice(0,600);}catch(e){}apis.push({st:r.status(),m:r.request().method(),url:u.replace(BASE,'').slice(0,90),b});}});
await page.goto(BASE+'/sys/ai/chat',{waitUntil:'domcontentloaded',timeout:30000});
try{await page.waitForLoadState('networkidle',{timeout:8000});}catch(e){}
await sleep(2000);
// 默认 org/workspace/user 值
const vals=await page.evaluate(()=>[...document.querySelectorAll('input')].map(i=>({ph:i.placeholder,v:i.value})).slice(0,5));
console.log('默认租户:',JSON.stringify(vals));
const ta=page.locator('textarea').first();
await ta.fill('美国站最近7天的销售额是多少？');
await sleep(300);
// 点发送
try{await page.locator('button').filter({hasText:'发送'}).first().click({timeout:4000});}catch(e){console.log('发送点击失败',e.message.slice(0,80));}
// 等待回答
await sleep(20000);
const ans=await page.evaluate(()=>document.body.innerText.replace(/\s+/g,' ').slice(-1500));
console.log('=== 回答区文本(尾部) ===',ans.slice(-1200));
console.log('=== 写API ===');apis.forEach(a=>console.log(' ',a.st,a.m,a.url,a.b.slice(0,180)));
fs.writeFileSync('/workspace/aec/outputs/acc-ai-ask.json',JSON.stringify({apis,answer:ans},null,2));
await browser.close();
