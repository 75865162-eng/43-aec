import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const b=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const p=await (await b.newContext({viewport:{width:1600,height:1000}})).newPage();
const errs=[]; p.on('pageerror',e=>errs.push(String(e).slice(0,200)));
await p.goto(BASE+'/login',{waitUntil:'domcontentloaded'});await sleep(1500);
await p.locator('button.mc-login-fab').click().catch(()=>{});await sleep(1000);
await p.locator('input[placeholder="Account"]').fill('1').catch(()=>{});
await p.locator('input[placeholder="Password"]').fill('1').catch(()=>{});
await p.locator('button.tt-submit').click().catch(()=>{});await sleep(3500);
// 展开产品
await p.getByText('产品',{exact:true}).first().click().catch(()=>{});await sleep(1200);
// 点 AI模型配置
const cfg=p.getByText('AI模型配置',{exact:true}).first();
console.log('cfg count=',await cfg.count());
await cfg.click().catch(e=>errs.push('click:'+String(e).slice(0,150)));
await sleep(7000);
console.log('URL:',p.url());
const body=(await p.evaluate(()=>document.body?.innerText||'')).replace(/\s+/g,' ');
console.log('BODY TAIL:',body.slice(-500));
console.log('hasSave=',body.includes('保存配置'),'hasProbe=',body.includes('测试连通'),'hasConfigTitle=',body.includes('AI 模型配置'));
console.log('errs=',errs);
await p.screenshot({path:'/workspace/aec/outputs/ai-settings-final.png'});
await b.close();
