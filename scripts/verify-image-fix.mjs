import { chromium } from 'playwright';
import fs from 'fs';
const BASE='https://aecob.com';
const TOKEN=fs.readFileSync('/workspace/aec/outputs/acc-token-domain.txt','utf8').trim();
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
await ctx.addInitScript(t=>{localStorage.setItem('jsessionid',t);localStorage.setItem('jsessiontime',String(Date.now()));},TOKEN);
const page=await ctx.newPage();
const errs=[];
page.on('pageerror',e=>errs.push(String(e)));
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:40000});
try{await page.waitForLoadState('networkidle',{timeout:15000});}catch(e){}
await sleep(4000);
// 滚动触发懒加载
await page.evaluate(()=>window.scrollTo(0,600));
await sleep(2000);
const imgs=await page.evaluate(()=>{
  const out=[];
  document.querySelectorAll('img').forEach(im=>{
    const src=im.getAttribute('src')||'';
    if(src.includes('/photo/')||src.includes('productImg')){
      out.push({src:src.slice(0,140),naturalWidth:im.naturalWidth,complete:im.complete});
    }
  });
  return out;
});
const ok=imgs.filter(i=>i.naturalWidth>0).length;
const broken=imgs.filter(i=>i.naturalWidth===0);
console.log('URL:',page.url());
console.log('商品图片总数:',imgs.length,'| 加载成功:',ok,'| 失败:',broken.length);
for(const b of broken.slice(0,5)) console.log('  BROKEN:',b.src);
console.log('JS错误:',errs.length);
const result={url:page.url(),total:imgs.length,loaded:ok,broken:broken.length,brokenSamples:broken.slice(0,5),jsErrors:errs.slice(0,3),verifiedAt:new Date().toISOString()};
fs.writeFileSync('/workspace/aec/outputs/verify-image-fix.json',JSON.stringify(result,null,2));
await browser.close();
