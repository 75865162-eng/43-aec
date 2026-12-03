import paramiko, json

exp = json.load(open('/workspace/aec/outputs/db-expected.json'))
skus = sorted(exp.keys())
print('期望SKU数', len(skus))

c = paramiko.SSHClient(); c.set_missing_host_key_policy(paramiko.AutoAddPolicy())
c.connect('43.143.28.153', 22, username='ubuntu', password='qGNX4*U[7-xv', timeout=25, allow_agent=False, look_for_keys=False)

db = {}  # sku -> (day7, rate7) 取有值的那条
for i in range(0, len(skus), 120):
    chunk = skus[i:i+120]
    inlist = ','.join("'%s'" % s.replace("'", "''") for s in chunk)
    q = ("SELECT i.sku,ses.session_day7,ses.session_rate7 FROM t_product_info i "
         "INNER JOIN t_product_in_ses ses ON ses.pid=i.id "
         "WHERE i.sku IN (%s) AND ses.session_day7 IS NOT NULL" % inlist)
    cmd = "sudo docker exec wm-p0-mysql mysql -uroot -p123456 -D db_amazon -N -e " + '"' + q + '"' + " 2>/dev/null"
    stdin, stdout, stderr = c.exec_command(cmd, timeout=60)
    for line in stdout.read().decode(errors='ignore').splitlines():
        parts = line.split('\t')
        if len(parts) >= 3 and parts[0] in exp:
            sku = parts[0]
            try:
                day7 = float(parts[1]); rate7 = float(parts[2])
                db.setdefault(sku, []).append((day7, rate7))
            except ValueError:
                pass

c.close()
print('DB查到有值SKU', len(db))

def close(a, b):
    if a is None and b is None: return True
    if a is None or b is None: return False
    return abs(float(a) - float(b)) < 0.0002

mismatch = []
matched = 0
no_db = []
for sku, e in exp.items():
    es = e['sessions']; er = e['rate']
    if sku not in db:
        no_db.append(sku); continue
    # 任一条DB记录同时匹配 sessions+rate 即算通过
    ok = any(close(es, d7) and close(er, r7) for d7, r7 in db[sku])
    if ok: matched += 1
    else: mismatch.append({'sku': sku, 'api_sessions': es, 'api_rate': er, 'db_rows': db[sku][:4]})

print('三层匹配(DB=API)', matched)
print('DB无记录', len(no_db), no_db[:10])
print('三层不一致', len(mismatch))
for m in mismatch[:30]:
    print('  MISMATCH', m)

json.dump({'expCount': len(exp), 'dbFound': len(db), 'matched': matched, 'noDb': no_db, 'mismatch': mismatch},
          open('/workspace/aec/outputs/db-three-layer-verify.json', 'w'), ensure_ascii=False, indent=2)
