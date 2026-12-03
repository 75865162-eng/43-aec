import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const TOKEN=process.argv[2];
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1680,height:1050}});
await ctx.addInitScript((t)=>{localStorage.setItem('jsessionid',t);localStorage.setItem('jsessiontime',String(Date.now()));},TOKEN);
const page=await ctx.newPage();
const calls=[],errs=[];
page.on('request',r=>{if(r.url().includes('getWarehouse'))calls.push(r.url());});
page.on('response',async r=>{if(r.url().includes('getWarehouse')){let t='';try{t=await r.text();}catch(e){};if(t.includes('ambiguous')||r.status()>=400)errs.push(r.status()+' '+t.slice(0,200));}});
await page.goto(BASE+'/amazon/inventory/fba',{waitUntil:'domcontentloaded',timeout:25000});await sleep(3000);
// 点产品信息列排序
calls.length=0;errs.length=0;
try{
  const th=page.locator('th .cell',{hasText:'产品信息'}).first();
  await th.click({timeout:4000});await sleep(2500);
  console.log('=== 点产品信息排序后 ===');
  console.log('请求数:',calls.length);
  calls.slice(0,2).forEach(c=>console.log('  URL:',c.slice(0,220)));
  console.log('错误数:',errs.length);errs.slice(0,3).forEach(e=>console.log('  ',e));
}catch(e){console.log('点击失败:',e.message.slice(0,150));}
// 翻页
try{
  const next=page.locator('.el-pager li.number',{hasText:'2'}).first();
  await next.click({timeout:4000});await sleep(2500);
  console.log('=== 翻到第2页后 ===');
  console.log('错误数:',errs.length);errs.slice(0,3).forEach(e=>console.log('  ',e));
}catch(e){console.log('翻页点击失败:',e.message.slice(0,150));}
await browser.close();
