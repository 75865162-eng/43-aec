import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
// 从备份文件取4个回填SKU做抽查
const lines=fs.readFileSync('/workspace/aec/outputs/image-fill-backup-20261201.txt','utf8').split('\n').filter(l=>l.includes('\t')&&!l.includes('sku\t'));
const samples=[];const seen=new Set();
for(const l of lines){const [sku,mkt,asin,img]=l.split('\t');if(sku&&!seen.has(sku)){seen.add(sku);samples.push({sku,mkt,asin,img});}if(samples.length>=5)break;}
console.log('抽查SKU:',samples.map(s=>s.sku).join(', '));

const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1680,height:1050}});
const lp=await ctx.newPage();
await lp.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000});await sleep(1200);
await lp.locator('button.mc-login-fab').click();await sleep(800);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click();await sleep(3000);
await lp.close();
const page=await ctx.newPage();
let latest=[];
page.on('response',async r=>{if(r.url().includes('productInfo/productList')){try{const j=await r.json();if(j?.data?.records?.length)latest=j.data.records;}catch(e){}}});
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(2000);
const inp=page.locator('input[placeholder="请输入"]').first();
const results=[];
for(const s of samples){
  await inp.fill(s.sku);await sleep(500);await inp.press('Enter');await sleep(2500);
  const rec=latest.find(r=>r.sku===s.sku);
  const dom=await page.evaluate(()=>{const img=document.querySelector('.el-table__body tbody tr img');return img?{src:img.getAttribute('src'),w:img.naturalWidth,h:img.naturalHeight}:null;});
  results.push({sku:s.sku,mkt:s.mkt,asin:s.asin,apiImage:rec?.image||null,domSrc:dom?.src||null,naturalW:dom?.w||0,ok:!!(dom&&dom.w>0)});
  console.log(s.sku,'| api image=',rec?.image?'有URL':'空','| DOM naturalWidth=',dom?.w,'| OK=',!!(dom&&dom.w>0));
}
fs.writeFileSync('/workspace/aec/outputs/image-batch-ui-verify.json',JSON.stringify(results,null,2));
await page.screenshot({path:'/workspace/aec/outputs/image-batch-ui-verify.png'});
await browser.close();
const okCount=results.filter(r=>r.ok).length;
console.log('\n抽查通过:',okCount,'/',results.length);
