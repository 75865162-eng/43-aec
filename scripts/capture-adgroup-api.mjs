import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext();
const page=await ctx.newPage();
const caps=[];
page.on('response',async r=>{
  const u=r.url();
  if(/advAdgroupManager|getAdgroups|getAdGroupList/.test(u) && /json|javascript/i.test(r.headers()['content-type']||'')){
    try{const txt=await r.text();caps.push({url:u.split('/').pop(),txt,hasBad:txt.includes('竝'),hasGood:txt.includes('竞')});}catch(e){}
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
console.log('捕获接口数',caps.length);
for(const c of caps){
  console.log('---',c.url,'has竝=',c.hasBad,'has竞=',c.hasGood,'len=',c.txt.length);
  if(c.hasBad){const i=c.txt.indexOf('竝');console.log('  竝上下文:',c.txt.slice(Math.max(0,i-40),i+40));fs.writeFileSync('outputs/ad-api-bad.json',c.txt);}
}
await browser.close();
