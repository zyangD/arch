import pymysql, json
cfg=dict(host='127.0.0.1',port=3306,user='root',password='1234',database='ARCH_MANAGER',charset='utf8mb4')
try:
    c=pymysql.connect(**cfg)
except Exception as e:
    print("CONN_ERR",e); raise SystemExit
cur=c.cursor()
def cols(t):
    cur.execute("SELECT COLUMN_NAME,COLUMN_TYPE,COLUMN_COMMENT FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA='ARCH_MANAGER' AND TABLE_NAME=%s ORDER BY ORDINAL_POSITION",(t,))
    return cur.fetchall()
for t in ['trench_attachment','relic_attachment','trench_small_find_register','trench_drawing_register','trench_photograph_register']:
    print("==",t,"==")
    try:
        for r in cols(t):
            print("  ",r[0],r[1],"//",r[2])
    except Exception as e:
        print("  ERR",e)
c.close()
