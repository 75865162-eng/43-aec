import { chromium } from 'playwright';
const BASE='http://43.143.28.153:8080';
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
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
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(2500);
// 图1：顶部组织端筛选+表头
await page.screenshot({path:'/workspace/aec/outputs/org-confirm-top.png'});
// 图2：滚动到有值SKU 08-UIWH-TGL0 行
const row=page.locator('.el-table__body tbody tr').filter({hasText:'08-UIWH-TGL0'});
let found=false;
try{await row.first().scrollIntoViewIfNeeded({timeout:8000});found=true;}catch(e){}
await sleep(800);
await page.screenshot({path:'/workspace/aec/outputs/org-confirm-datarow.png'});
console.log('找到有值行',found);
// 打印该行文本
if(found)console.log('行文本:',(await row.first().innerText()).replace(/\s+/g,' '));
await browser.close();
