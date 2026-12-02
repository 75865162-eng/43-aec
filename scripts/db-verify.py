import paramiko, sys
c=paramiko.SSHClient();c.set_missing_host_key_policy(paramiko.AutoAddPolicy())
c.connect('43.143.28.153',22,username='ubuntu',password='qGNX4*U[7-xv',timeout=25,allow_agent=False,look_for_keys=False)
query = sys.argv[1] if len(sys.argv)>1 else "SELECT 1"
# 用单引号包住SQL，SQL内部避免单引号冲突：外部交给shell时用双引号包 -e 内容
cmd = "sudo docker exec wm-p0-mysql mysql -uroot -p123456 -D db_amazon -e " + '"' + query + '"' + " 2>&1"
i,o,e=c.exec_command(cmd,timeout=40)
print(o.read().decode(errors='ignore'))
err=e.read().decode(errors='ignore')
if err.strip(): print('ERR:',err[:300])
c.close()
