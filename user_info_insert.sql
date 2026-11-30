-- =============================================================
-- user_info 表插入 SQL
-- 数据库：ARCH_MANAGER (MySQL 8.0)
-- 约定（务必遵守）：
--   1. DB_ID 主键用 UUID() 生成（或应用层 UUID 字符串）
--   2. USER_PASSWORD 必须存 MD5(明文) 的 32 位小写，绝不存明文
--   3. ROLE: 1=领队；2=学生   STATUS: 0=正常；1=禁用
--   4. FIRST_LOGIN: 1=首次登录需重置密码；0=已重置
--   5. 审计字段 CREATE_TIME / UPDATE_TIME / DELETE_FLAG 一起写入
-- =============================================================

-- 方式一：直接写（推荐，DB_ID 交给数据库 UUID 生成）
INSERT INTO user_info
  (DB_ID, USER_CODE, USER_NAME, USER_PASSWORD, ROLE, STATUS, FIRST_LOGIN, CREATE_TIME, UPDATE_TIME, DELETE_FLAG)
VALUES
  -- 领队：陈思远，密码 123456 -> MD5
  (UUID(), 'U001', '陈思远', 'e10adc3949ba59abbe56e057f20f883e', 1, 0, 1, NOW(), NOW(), 0),
  -- 学生：李雪，密码 123456 -> MD5
  (UUID(), 'U002', '李雪',   'e10adc3949ba59abbe56e057f20f883e', 2, 0, 1, NOW(), NOW(), 0);

-- 方式二：应用层已生成 UUID 字符串时（DB_ID 显式传入）
-- INSERT INTO user_info
--   (DB_ID, USER_CODE, USER_NAME, USER_PASSWORD, ROLE, STATUS, FIRST_LOGIN, CREATE_TIME, UPDATE_TIME, DELETE_FLAG)
-- VALUES
--   ('0f8c7b6a-1c2d-4e3f-9a0b-123456789abc', 'U003', '王明',
--    'e99a18c428cb38d5f260853678922e03', 2, 0, 1, NOW(), NOW(), 0);  -- 密码 abc123 的 MD5

-- 常用明文 -> MD5 速查（生成后替换 USER_PASSWORD 即可）
--   123456 -> e10adc3949ba59abbe56e057f20f883e
--   abc123 -> e99a18c428cb38d5f260853678922e03
--   654321 -> 4bcc65aff4964fc1f02a9e9d3d5e4e4b  (注意：项目实测李雪/陈思远库内密码为 654321)

-- 批量占位模板（替换 <...> 后执行）：
-- INSERT INTO user_info
--   (DB_ID, USER_CODE, USER_NAME, USER_PASSWORD, ROLE, STATUS, FIRST_LOGIN, CREATE_TIME, UPDATE_TIME, DELETE_FLAG)
-- VALUES
--   (UUID(), '<USER_CODE>', '<USER_NAME>', '<MD5_32小写>', <ROLE>, <STATUS>, 1, NOW(), NOW(), 0);
