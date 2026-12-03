import paramiko, json, re
# 从 no-donor-158.txt 提取唯一 ASIN
lines=open('/workspace/aec/outputs/no-donor-158.txt').read().splitlines()
asins=[]
for l in lines:
    p=l.split('\t')
    if len(p)>=3 and re.match(r'^B[A-Z0-9]{9}$',p[2]) and p[2] not in asins:
        asins.append(p[2])
print('唯一ASIN数',len(asins))

c=paramiko.SSHClient();c.set_missing_host_key_policy(paramiko.AutoAddPolicy())
c.connect('43.143.28.153',22,username='ubuntu',password='qGNX4*U[7-xv',timeout=25,allow_agent=False,look_for_keys=False)
# 拿token
cmd="curl -s -X POST http://127.0.0.1:8080/admin/api/v1/auth/login -H 'Content-Type: application/json' -d '{\"account\":\"1\",\"password\":\"1\"}'"
i,o,e=c.exec_command(cmd,timeout=30)
tok=json.loads(o.read().decode()).get('data',{}).get('session','')
print('token len',len(tok))

result={}  # asin -> {found, has_image, main_link, status}
for idx in range(0,len(asins),5):
    batch=asins[idx:idx+5]
    arr=json.dumps(batch)
    payload='{"asins":'+arr+',"marketplaceids":["ATVPDKIKX0DER"],"amazonauthid":"2126376047930757122"}'
    cmd="curl -s -H 'jsessionid: %s' -H 'token: %s' -H 'Content-Type: application/json' -X POST -d '%s' http://127.0.0.1:8080/amazon/api/v1/report/product/listing/findAsinInfo" % (tok,tok,payload)
    i,o,e=c.exec_command(cmd,timeout=60)
    txt=o.read().decode(errors='ignore')
    try:
        d=json.loads(txt); items=d.get('data') or []
    except Exception as ex:
        items=[]; print('parse err',batch,txt[:100])
    found=set()
    for it in items:
        a=it.get('asin'); found.add(a)
        main=None
        for imggrp in (it.get('images') or []):
            for im in (imggrp.get('images') or []):
                if im.get('variant')=='MAIN': main=im.get('link');break
            if main:break
        result[a]={'found':True,'has_image':bool(main),'main_link':main}
    for a in batch:
        if a not in result: result[a]={'found':False,'has_image':False,'main_link':None}
    print('batch',idx,'done')

c.close()
found=sum(1 for v in result.values() if v['found'])
withimg=sum(1 for v in result.values() if v['has_image'])
print('\n=== 汇总 ===')
print('查到商品',found,'/',len(asins),'| 其中有MAIN图',withimg,'| 查不到',len(asins)-found)
print('\n=== 有图但库里没存的(系统漏拉) ===')
for a,v in result.items():
    if v['found'] and v['has_image']: print(' ',a,v['main_link'])
print('\n=== 查不到商品(官方无此ASIN) 前20 ===')
cnt=0
for a,v in result.items():
    if not v['found']:
        print(' ',a);cnt+=1
        if cnt>=20:break
json.dump(result,open('/workspace/aec/outputs/catalog-68-result.json','w'),ensure_ascii=False,indent=2)
