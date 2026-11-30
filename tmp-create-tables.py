import pymysql

conn = pymysql.connect(
    host='localhost', port=3306, user='root', password='1234',
    database='ARCH_MANAGER', charset='utf8mb4',
    autocommit=True
)
cur = conn.cursor()

ddl_user = """
CREATE TABLE IF NOT EXISTS user_info (
  DB_ID         VARCHAR(50)  NOT NULL,
  USER_CODE     VARCHAR(10)  DEFAULT NULL COMMENT '用户编码',
  USER_NAME     VARCHAR(50)  DEFAULT NULL COMMENT '用户姓名',
  USER_PASSWORD VARCHAR(50)  DEFAULT NULL COMMENT '登录密码',
  ROLE          INT          DEFAULT NULL COMMENT '角色标识：1=领队；2=学生',
  STATUS        INT          DEFAULT 0   COMMENT '状态：0=正常；1=禁用',
  FIRST_LOGIN   TINYINT(1)   DEFAULT 1   COMMENT '是否首次登录：1=需重置密码；0=已重置',
  CREATE_TIME   DATETIME     DEFAULT NULL COMMENT '插入时间',
  UPDATE_TIME   DATETIME     DEFAULT NULL COMMENT '更新时间',
  DELETE_FLAG   TINYINT(1)   DEFAULT 0   COMMENT '删除标志：0=正常，1=已删除',
  PRIMARY KEY (DB_ID),
  UNIQUE KEY uk_user_name (USER_NAME)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户信息表';
"""

ddl_diary = """
CREATE TABLE IF NOT EXISTS diary_info (
  DB_ID         VARCHAR(50)  NOT NULL,
  USER_CODE     VARCHAR(10)  DEFAULT NULL COMMENT '用户编码',
  DIARY_DATE    DATE         DEFAULT NULL COMMENT '日记日期',
  DIARY_CONTENT VARCHAR(500) DEFAULT NULL COMMENT '日记内容',
  DIARY_WEATHER VARCHAR(20)  DEFAULT NULL COMMENT '天气',
  CREATE_TIME   DATETIME     DEFAULT NULL COMMENT '插入时间',
  UPDATE_TIME   DATETIME     DEFAULT NULL COMMENT '更新时间',
  DELETE_FLAG   TINYINT(1)   DEFAULT 0   COMMENT '删除标志：0=正常，1=已删除',
  PRIMARY KEY (DB_ID),
  KEY idx_user_code (USER_CODE)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='发掘日记表';
"""

cur.execute(ddl_user)
cur.execute(ddl_diary)
print("Tables created (user_info, diary_info).")

# Insert test users so login can be exercised
cur.execute("SELECT COUNT(*) FROM user_info WHERE USER_NAME IN ('陈思远','李雪')")
existing = cur.fetchone()[0]
if existing == 0:
    cur.execute(
        "INSERT INTO user_info (DB_ID,USER_CODE,USER_NAME,USER_PASSWORD,ROLE,STATUS,CREATE_TIME,UPDATE_TIME,DELETE_FLAG) "
        "VALUES (%s,%s,%s,%s,%s,%s,NOW(),NOW(),0),(%s,%s,%s,%s,%s,%s,NOW(),NOW(),0)",
        ('U001-TEST-0001','U001','陈思远','e10adc3949ba59abbe56e057f20f883e',1,0,
         'U002-TEST-0002','U002','李雪','e10adc3949ba59abbe56e057f20f883e',2,0)
    )
    print("Inserted test users: 陈思远(U001,领队)/李雪(U002,学生), password=123456 (MD5=e10adc3949ba59abbe56e057f20f883e)")
else:
    print("Test users already present, skip insert.")

cur.execute("DESCRIBE user_info")
print("user_info columns:", [r[0] for r in cur.fetchall()])
cur.execute("DESCRIBE diary_info")
print("diary_info columns:", [r[0] for r in cur.fetchall()])

cur.close()
conn.close()
