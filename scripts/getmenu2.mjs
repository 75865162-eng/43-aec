import { chromium } from 'playwright';
import fs from 'fs';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const browser=await chromium.launch({headless:true,executablePath:'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
const ctx=await browser.newContext({viewport:{width:1600,height:1000}});
const lp=await ctx.newPage();
await lp.goto(BASE+'/login',{waitUntil:'domcontentloaded',timeout:25000}); await sleep(1200);
await lp.locator('button.mc-login-fab').click(); await sleep(900);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click(); await sleep(3500);
await lp.close();
const page=await ctx.newPage();
let menu=null;
page.on('response',async resp=>{
  if(resp.url().includes('menus/route')){try{menu=await resp.json();}catch(e){}}
});
await page.goto(BASE+'/home',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:8000});}catch(e){}
await sleep(1500);
fs.writeFileSync('/workspace/aec/outputs/menu-route.json',JSON.stringify(menu,null,2));
function walk(nodes,path,out){
  for(const n of nodes||[]){
    const comp=(n.component||'')+'';
    const title=(n.meta?.title||n.name||'')+'';
    const p=path+'/'+(n.path||'');
    if(/product|listing|inventory|商品|库存/i.test(comp+' '+title+' '+p)) out.push({path:p,component:comp,title});
    walk(n.children,p,out);
  }
}
const out=[];walk(menu?.data||[],'',out);
console.log('menu code=',menu?.code,' nodes=',menu?.data?.length);
console.log(JSON.stringify(out,null,2));
await browser.close();
