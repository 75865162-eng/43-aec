import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext();
const page=await ctx.newPage();
await page.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(1000);
await page.locator('button.mc-login-fab').click();await sleep(600);
await page.locator('input[placeholder="Account"]').fill('1');
await page.locator('input[placeholder="Password"]').fill('1');
await page.locator('button.tt-submit').click();await sleep(3000);

// 浏览器fetch该JS，检查"动态"后字节
const r=await page.evaluate(async()=>{
  const resp=await fetch('/static/js/bidding_tactics_sp-BCVOdpRG.js',{cache:'no-store'});
  const buf=await resp.arrayBuffer();
  const bytes=new Uint8Array(buf);
  // 找'动态' e5 8a a8 e6 80 81
  const key=[0xe5,0x8a,0xa8,0xe6,0x80,0x81];
  const out=[];
  for(let i=0;i<bytes.length-key.length;i++){
    let ok=true;for(let k=0;k<key.length;k++)if(bytes[i+k]!==key[k]){ok=false;break;}
    if(ok){const seg=Array.from(bytes.slice(i,i+12)).map(b=>b.toString(16).padStart(2,'0')).join('');out.push(seg);if(out.length>=4)break;}
  }
  return {status:resp.status,len:bytes.length,segs:out,ct:resp.headers.get('content-type'),enc:resp.headers.get('content-encoding')};
});
console.log('浏览器fetch JS:',JSON.stringify(r));

// 定位DOM中"Dynamic竞/竝"元素
const dom=await page.evaluate(()=>{
  const out=[];
  const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);
  let n;
  while((n=walker.nextNode())){
    const t=n.textContent||'';
    if(t.includes('竝')||t.includes('竞')){
      const p=n.parentElement;
      out.push({text:t.trim(),tag:p?.tagName,cls:(p?.className||'').toString().slice(0,50),html:p?.outerHTML.slice(0,200)});
    }
  }
  return out;
});
console.log('DOM竞/竝元素:',JSON.stringify(dom,null,2).slice(0,1500));
await browser.close();
