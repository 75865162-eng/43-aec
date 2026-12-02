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
// 直接fetch浏览器实际加载的那3个JS
for(const f of ['bidding_tactics_sp-DQW4nlZ1.js','bidding_tactics_sp-CDn5B63a.js','bidding_tactics_sp-Dx1ddMN7.js','bidding_tactics_sp-BCVOdpRG.js']){
  const r=await page.evaluate(async(fn)=>{
    const resp=await fetch('/static/js/'+fn);
    const buf=await resp.arrayBuffer();const b=new Uint8Array(buf);
    const key=[0xe5,0x8a,0xa8,0xe6,0x80,0x81]; // 动态
    let found=[];
    for(let i=0;i<b.length-6;i++){let ok=true;for(let k=0;k<6;k++)if(b[i+k]!==key[k]){ok=false;break;}
      if(ok){found.push(Array.from(b.slice(i,i+12)).map(x=>x.toString(16).padStart(2,'0')).join(''));if(found.length>=3)break;}}
    return {status:resp.status,len:b.length,ct:resp.headers.get('content-type'),found};
  },f);
  console.log(f,JSON.stringify(r));
}
await browser.close();
