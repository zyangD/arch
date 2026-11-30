"""
在 user_info 表中插入一个用户，密码使用 MD5(32 位小写) 编码。
数据库信息（与项目一致）：
  MySQL 8.0 / ARCH_MANAGER / root / 1234 / localhost:3306 / utf8mb4
依赖：pymysql
运行：python insert_user_example.py
"""
import hashlib
import pymysql
import uuid

# ---- 要插入的用户信息（按实际情况修改）----
USER_CODE   = "U003"          # 用户编码，VARCHAR(10)，全局唯一
USER_NAME   = "王明"           # 用户姓名，VARCHAR(50)，UNIQUE KEY，不能重复
PLAIN_PWD   = "abc123"        # 明文密码（仅在本地做 MD5，不入库）
ROLE        = 2               # 角色：1=领队；2=学生
STATUS      = 0               # 状态：0=正常；1=禁用
FIRST_LOGIN = 1               # 1=首次登录需重置密码；0=已重置
# -----------------------------------------

def md5_hex(text: str) -> str:
    """返回 32 位小写 MD5 摘要（与项目存储约定一致）。"""
    return hashlib.md5(text.encode("utf-8")).hexdigest()

def main():
    conn = pymysql.connect(
        host="localhost", port=3306, user="root", password="1234",
        database="ARCH_MANAGER", charset="utf8mb4", autocommit=False
    )
    try:
        cur = conn.cursor()
        sql = (
            "INSERT INTO user_info "
            "(DB_ID, USER_CODE, USER_NAME, USER_PASSWORD, ROLE, STATUS, "
            " FIRST_LOGIN, CREATE_TIME, UPDATE_TIME, DELETE_FLAG) "
            "VALUES (%s, %s, %s, %s, %s, %s, %s, NOW(), NOW(), 0)"
        )
        params = (
            str(uuid.uuid4()),            # DB_ID 主键，用 UUID 保证唯一
            USER_CODE,
            USER_NAME,
            md5_hex(PLAIN_PWD),           # 入库的是 MD5，而非明文
            ROLE,
            STATUS,
            FIRST_LOGIN,
        )
        cur.execute(sql, params)
        conn.commit()
        print(f"插入成功：{USER_NAME}({USER_CODE})，密码 MD5={md5_hex(PLAIN_PWD)}")
    except pymysql.err.IntegrityError as e:
        conn.rollback()
        print("插入失败（唯一键冲突等）：", e)
    finally:
        cur.close()
        conn.close()

if __name__ == "__main__":
    main()
