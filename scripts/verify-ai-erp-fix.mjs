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
page.on('response',async r=>{const u=r.url();if(u.includes('/ai/api/v1/chat')){let b='';try{b=await r.text();}catch(e){}apis.push({st:r.status(),b:b.slice(0,3000)});}});
await page.goto(BASE+'/sys/ai/chat',{waitUntil:'domcontentloaded',timeout:30000});
try{await page.waitForLoadState('networkidle',{timeout:8000});}catch(e){}
await sleep(1500);
// 问一个需要 ERP 数据的问题
await page.locator('textarea').first().fill('美国站最近7天的销售额和订单数是多少？请用数据回答');
await sleep(300);
try{await page.locator('button').filter({hasText:'发送'}).first().click({timeout:4000});}catch(e){}
await sleep(30000);
const ans=await page.evaluate(()=>document.body.innerText.replace(/\s+/g,' ').slice(-2500));
console.log('=== 回答区(尾部) ===',ans.slice(-2000));
console.log('=== chat API ===');apis.forEach(a=>console.log(' ST',a.st,'\n',a.b.slice(0,2500)));
fs.writeFileSync('/workspace/aec/outputs/verify-ai-erp-fix.json',JSON.stringify({apis,answer:ans},null,2));
await browser.close();
