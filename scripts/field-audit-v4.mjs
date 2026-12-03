import { chromium } from 'playwright';
import fs from 'fs';
const BASE = 'http://43.143.28.153:8080';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const browser = await chromium.launch({ headless: true, executablePath: '/usr/bin/chromium', args: ['--no-sandbox', '--disable-dev-shm-usage'] });
const ctx = await browser.newContext({ viewport: { width: 1680, height: 1050 } });
const lp = await ctx.newPage();
await lp.goto(BASE + '/login', { waitUntil: 'domcontentloaded', timeout: 25000 }); await sleep(1200);
await lp.locator('button.mc-login-fab').click(); await sleep(800);
await lp.locator('input[placeholder="Account"]').fill('1');
await lp.locator('input[placeholder="Password"]').fill('1');
await lp.locator('button.tt-submit').click(); await sleep(3000);
await lp.close();

const page = await ctx.newPage();
let apiBySku = {};
const reqLog = [];
page.on('request', r => {
  if (r.url().includes('productInfo/productList')) {
    try { const pd = r.postDataJSON?.()||JSON.parse(r.postData()); reqLog.push({page:pd.currentpage, size:pd.pagesize}); } catch(e){}
  }
});
page.on('response', async r => {
  if (r.url().includes('productInfo/productList')) {
    try { const j=await r.json(); (j?.data?.records||[]).forEach(rec=>{apiBySku[rec.sku]=rec;}); } catch(e){}
  }
});
function parseRow(o){
  const t4=(o.c4||'').replace(/\s+/g,' ');const g=re=>{const m=t4.match(re);return m?m[1]:null;};
  return {dom_sku:o.sku,dom_asin:o.asin,dom_price:o.price,
    dom_avgSalesDay:g(/日均销量\s+(\S+)/),dom_rank:g(/销量排名\s+(\S+)/),
    dom_sumweek:g(/7天销量\s+(\S+)/),dom_sales30:g(/30日销量\|退货\s+(\S+)/),
    dom_sessions:g(/7日访问量\|转化率\s+(\S+)\s*\|/),dom_rate:g(/7日访问量\|转化率\s+\S+\s*\|\s*(\S+)/),
    dom_buybox:g(/购物车比例\s+(\S+)/),dom_stock:g(/可售库存\s+(\S+)/),dom_days:g(/可售天数\s+(\S+)/),c4:o.c4};
}
async function grabDOM(){
  const raw=await page.evaluate(()=>[...document.querySelectorAll('.el-table__body tbody tr')].map(tr=>{
    const c=[...tr.querySelectorAll('td')];const c4=c[4]?.innerText.replace(/\s+/g,' ').trim()||'';const c2=c[2];
    const skuEl=c2?.querySelector('.font-bold.font-medium span, .font-bold.font-medium');
    const asinEl=[...c2?.querySelectorAll('span,a')||[]].find(e=>/^B[A-Z0-9]{9}$/.test(e.innerText.trim()));
    const pm=(c[3]?.innerText||'').match(/\$\s*([\d,.]+)/);
    return {sku:skuEl?.innerText.trim()||'',asin:asinEl?.innerText.trim()||'',price:pm?pm[1]:null,c4};
  }));
  return raw.map(parseRow);
}
await page.goto(BASE+'/amazon/sale/listing',{waitUntil:'domcontentloaded',timeout:25000});
try{await page.waitForLoadState('networkidle',{timeout:10000});}catch(e){}
await sleep(1500);
// 设每页100
await page.locator('.el-pagination__sizes .el-select').first().click();await sleep(400);
await Promise.all([page.waitForResponse(r=>r.url().includes('productInfo/productList'),{timeout:12000}),page.locator('.el-select-dropdown__item',{hasText:'100条/页'}).last().click()]);
await sleep(1500);
const totalPages=await page.evaluate(()=>{const it=[...document.querySelectorAll('.el-pagination .el-pager li')].map(x=>x.innerText.trim()).filter(x=>/^\d+$/.test(x));return it.length?Math.max(...it.map(Number)):7;});
console.log('总页数',totalPages);

const allRows=[];const pageFirstSkus=[];
for(let p=1;p<=totalPages;p++){
  if(p>1){
    // 点数字页码，等DOM第一行变化
    const before=(await grabDOM())[0]?.dom_sku;
    await Promise.all([page.waitForResponse(r=>r.url().includes('productInfo/productList'),{timeout:15000}),page.locator('.el-pagination .el-pager li').filter({hasText:new RegExp('^'+p+'$')}).first().click()]);
    // 等DOM变化
    for(let k=0;k<15;k++){await sleep(400);const after=(await grabDOM())[0]?.dom_sku;if(after!==before)break;}
  }
  const rows=await grabDOM();allRows.push(...rows);
  pageFirstSkus.push({page:p,first:rows[0]?.dom_sku,last:rows[rows.length-1]?.dom_sku,count:rows.length});
  console.log('页',p,'首',rows[0]?.dom_sku,'尾',rows[rows.length-1]?.dom_sku,'行',rows.length,'API累计',Object.keys(apiBySku).length);
}
console.log('请求分页记录:',JSON.stringify(reqLog));
const uniqSkus=new Set(allRows.map(r=>r.dom_sku));
console.log('DOM总行',allRows.length,'唯一SKU',uniqSkus.size,'API记录',Object.keys(apiBySku).length);

// 比对（修正格式化规则）
const norm=v=>{if(v==null)return'-';const s=String(v).trim();if(s==='')return'-';return s;};
const num=v=>{const n=parseFloat(String(v).replace(/[,%$]/g,''));return isNaN(n)?null:n;};
const ratePct=v=>{if(v==null||v==='')return'0%';const n=typeof v==='number'?v:parseFloat(v);return (Math.round(n*10000)/100)+'%';};
const fields=[
  {key:'sku',dom:'dom_sku',api:'sku',type:'str'},
  {key:'asin',dom:'dom_asin',api:'asin',type:'str'},
  {key:'price(售价)',dom:'dom_price',api:'changeprice',type:'num'},
  {key:'averageSalesDay(日均销量)',dom:'dom_avgSalesDay',api:'averageSalesDay',type:'num0'},
  {key:'rank(销量排名)',dom:'dom_rank',api:'rank',type:'str'},
  {key:'sumweek(7天销量)',dom:'dom_sumweek',api:'sumweek',type:'num0'},
  {key:'sales15(30日销量)',dom:'dom_sales30',api:'sales15',type:'num'},
  {key:'sessions(7日访问量)',dom:'dom_sessions',api:'sessions',type:'num'},
  {key:'sessionrate(转化率)',dom:'dom_rate',api:'sessionrate',type:'rate'},
  {key:'buybox(购物车比例)',dom:'dom_buybox',api:'buybox',type:'pct'},
  {key:'afnFulfillableQuantity(可售库存)',dom:'dom_stock',api:'afnFulfillableQuantity',type:'num'},
  {key:'dayfulfilla(可售天数)',dom:'dom_days',api:'dayfulfilla',type:'days'},
];
const summary={};const mismatches=[];
fields.forEach(f=>summary[f.key]={total:0,match:0,mismatch:0,apiNull:0});
let matchedRecs=0,noRec=0;
allRows.forEach(row=>{
  const rec=apiBySku[row.dom_sku];if(!rec){noRec++;return;}matchedRecs++;
  fields.forEach(f=>{
    const s=summary[f.key];s.total++;const dv=row[f.dom],av=rec[f.api];let exp,got,ok;
    if(f.type==='str'){exp=norm(av);got=norm(dv);ok=exp===got;}
    else if(f.type==='num'){const an=num(av),dn=num(dv);exp=an;got=dn;ok=(an===null&&dn===null)||(an===dn);}
    else if(f.type==='num0'){const an=num(av),dn=num(dv);exp=an;got=dn;ok=(an===null&&dn===null)||(an===0&&dn===null)||(an===dn);}
    else if(f.type==='rate'){exp=ratePct(av);got=norm(dv);ok=(exp===got);}
    else if(f.type==='pct'){const an=num(av);exp=an==null?'-%':an+'%';got=norm(dv);ok=(exp===got);}
    else if(f.type==='days'){const an=num(av),dn=num(dv);if(an!=null&&an>=180000){ok=(dv==='大于180');exp='大于180';got=norm(dv);}else{exp=an;got=dn;ok=(an===null&&dn===null)||(an===dn);}}
    if(f.type==='num'&&av==null)s.apiNull++;
    if(ok)s.match++;else{s.mismatch++;if(mismatches.length<300)mismatches.push({sku:row.dom_sku,field:f.key,dom:dv,api:av,exp,got});}
  });
});
const out={generatedAt:new Date().toISOString(),totalRowsParsed:allRows.length,uniqSkus:uniqSkus.size,apiRecords:Object.keys(apiBySku).length,matchedRecs,noRec,pageFirstSkus,summary,mismatches};
fs.writeFileSync('/workspace/aec/outputs/field-audit-v4.json',JSON.stringify(out,null,2));
// 导出全量DOM+API明细，供DB三层核验
fs.writeFileSync('/workspace/aec/outputs/field-audit-rows.json',JSON.stringify(allRows.map(r=>({
  sku:r.dom_sku,asin:r.dom_asin,
  dom:{price:r.dom_price,avgSalesDay:r.dom_avgSalesDay,rank:r.dom_rank,sumweek:r.dom_sumweek,sales30:r.dom_sales30,sessions:r.dom_sessions,rate:r.dom_rate,buybox:r.dom_buybox,stock:r.dom_stock,days:r.dom_days},
  api:{changeprice:apiBySku[r.dom_sku]?.changeprice,averageSalesDay:apiBySku[r.dom_sku]?.averageSalesDay,rank:apiBySku[r.dom_sku]?.rank,sumweek:apiBySku[r.dom_sku]?.sumweek,sales15:apiBySku[r.dom_sku]?.sales15,sessions:apiBySku[r.dom_sku]?.sessions,sessionrate:apiBySku[r.dom_sku]?.sessionrate,buybox:apiBySku[r.dom_sku]?.buybox,afnFulfillableQuantity:apiBySku[r.dom_sku]?.afnFulfillableQuantity,dayfulfilla:apiBySku[r.dom_sku]?.dayfulfilla}
})),null,2));
console.log('\n===== 逐字段核对结果 =====');
console.log('DOM行',allRows.length,'唯一SKU',uniqSkus.size,'API记录',Object.keys(apiBySku).length,'匹配',matchedRecs,'未匹配',noRec);
Object.entries(summary).forEach(([k,v])=>console.log(`${k.padEnd(34)} 总${String(v.total).padStart(3)} 匹配${String(v.match).padStart(3)} 不匹配${String(v.mismatch).padStart(3)} apiNull${String(v.apiNull).padStart(3)}`));
console.log('\n不匹配样例(前25):');
mismatches.slice(0,25).forEach(m=>console.log(' ',m.sku,'|',m.field,'| DOM=',m.dom,'| API=',m.api,'| exp=',m.exp,'got=',m.got));
await browser.close();console.log('DONE');
