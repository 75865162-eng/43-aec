import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const b=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const p=await (await b.newContext({viewport:{width:1600,height:1000}})).newPage();
await p.goto(BASE+'/login',{waitUntil:'domcontentloaded'});await sleep(1500);
await p.locator('button.mc-login-fab').click().catch(()=>{});await sleep(1000);
await p.locator('input[placeholder="Account"]').fill('1').catch(()=>{});
await p.locator('input[placeholder="Password"]').fill('1').catch(()=>{});
await p.locator('button.tt-submit').click().catch(()=>{});await sleep(3500);
// 对比：先点 AI技能中心(已知可用)，看内容区
await p.getByText('产品',{exact:true}).first().click().catch(()=>{});await sleep(1000);
await p.getByText('AI技能中心',{exact:true}).first().click().catch(()=>{});await sleep(4000);
console.log('=== AI技能中心 URL:',p.url());
console.log('SKILLS BODY:',(await p.evaluate(()=>document.body?.innerText||'')).replace(/\s+/g,' ').slice(-300));
// 再点 AI模型配置
await p.getByText('AI模型配置',{exact:true}).first().click().catch(()=>{});await sleep(5000);
console.log('=== 配置页 URL:',p.url());
const dom=await p.evaluate(()=>{
  const main=document.querySelector('main,.main-content,.app-main,#app > section,section') ;
  return {bodyHTML:(document.body?.innerHTML||'').length, mainTag:main?.tagName, mainHTML:(main?.innerHTML||'').slice(0,500), fullTail:(document.body?.innerHTML||'').slice(-800)};
});
console.log(JSON.stringify(dom,null,2));
await b.close();
