import { chromium } from 'playwright';
import fs from 'fs';
const BASE='https://aecob.com';
const TOKEN=fs.readFileSync('/workspace/aec/outputs/acc-token-domain.txt','utf8').trim();
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
await ctx.addInitScript(t=>{localStorage.setItem('jsessionid',t);localStorage.setItem('jsessiontime',String(Date.now()));},TOKEN);
const page=await ctx.newPage();
const hits=[];
page.on('response',async r=>{
  const u=r.url();
  if(/\/api\//.test(u) && /product|listing|image/i.test(u)){
    let b='';try{b=(await r.text()).slice(0,60000);}catch(e){}
    // 只保留含 image 字段的响应
    if(/"image"/.test(b)) hits.push({url:u.replace(BASE,''),st:r.status(),b});
  }
});
for(const path of ['/amazon/sale/listing','/amazon/listing/catalog']){
  try{await page.goto(BASE+path,{waitUntil:'domcontentloaded',timeout:40000});}catch(e){console.log('goto fail',path,e.message);}
  try{await page.waitForLoadState('networkidle',{timeout:12000});}catch(e){}
  await sleep(2500);
  console.log('=== page',path,'final:',page.url(),'hits:',hits.length);
}
console.log('总命中含image的响应:',hits.length);
for(const h of hits.slice(0,6)){
  try{
    const d=JSON.parse(h.b);
    let recs=d.data&&(d.data.records||d.data.rows||d.data.list)||d.records||[];
    if(!Array.isArray(recs)&&d.data&&Array.isArray(d.data))recs=d.data;
    console.log('URL',h.url,'ST',h.st,'记录数',recs.length);
    for(const r of recs.slice(0,5)) console.log('   sku=',r.sku||r.msku,'| image=',JSON.stringify(r.image),'| pimage=',JSON.stringify(r.pimage));
  }catch(e){console.log('URL',h.url,'ST',h.st,'RAW',h.b.slice(0,300));}
}
fs.writeFileSync('/workspace/aec/outputs/probe-product-image.json',JSON.stringify(hits.map(h=>({url:h.url,st:h.st})),null,2));
await browser.close();
