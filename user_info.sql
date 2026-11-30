-- =============================================================
-- user_info 用户信息表
-- 数据库：ARCH_MANAGER (MySQL 8.0)
-- 字符集：utf8mb4 / utf8mb4_unicode_ci
-- 约定：
--   - 字段大写蛇形命名，附中文 COMMENT
--   - 主键 DB_ID VARCHAR(50)，业务使用 UUID 生成
--   - 密码 USER_PASSWORD 存 MD5(32 位小写)，绝不存明文
--   - CREATE_TIME / UPDATE_TIME / DELETE_FLAG 为全表审计字段
--   - ROLE: 1=领队；2=指导老师；3=组长；4=学生
--     层级关系：领队 → 多个指导老师 → 多个组长 → 多个学生（树形）
--   - MANAGER_CODE: 上级用户编码，构建层级树；领队为 NULL
--   - STATUS: 0=正常；1=禁用
--   - FIRST_LOGIN: 1=首次登录需重置密码；0=已重置
-- =============================================================

-- 1) 建表
CREATE TABLE IF NOT EXISTS user_info (
  DB_ID         VARCHAR(50)  NOT NULL                COMMENT '主键',
  USER_CODE     VARCHAR(10)  DEFAULT NULL            COMMENT '用户编码',
  USER_NAME     VARCHAR(50)  DEFAULT NULL            COMMENT '用户姓名',
  USER_PASSWORD VARCHAR(32)  DEFAULT NULL            COMMENT '登录密码(MD5 32位小写)',
  ROLE          INT          DEFAULT NULL            COMMENT '角色标识：1=领队；2=指导老师；3=组长；4=学生',
  MANAGER_CODE  VARCHAR(10)  DEFAULT NULL            COMMENT '上级用户编码（层级管理：学生→组长→指导老师→领队）',
  STATUS        INT          DEFAULT 0               COMMENT '状态：0=正常；1=禁用',
  FIRST_LOGIN   TINYINT(1)   DEFAULT 1               COMMENT '是否首次登录：1=需重置密码；0=已重置',
  CREATE_TIME   DATETIME     DEFAULT NULL            COMMENT '插入时间',
  UPDATE_TIME   DATETIME     DEFAULT NULL            COMMENT '更新时间',
  DELETE_FLAG   TINYINT(1)   DEFAULT 0               COMMENT '删除标志：0=正常，1=已删除',
  PRIMARY KEY (DB_ID),
  UNIQUE KEY uk_user_code (USER_CODE),
  UNIQUE KEY uk_user_name (USER_NAME)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户信息表';

-- 2) 新增用户（密码必须先用 MD5(明文) 计算后入库）
--    MD5('654321') = c33367701511b4f6020ec61ded352059
--    完整 4 角色演示层级：陈思远(领队) → {李雪/周杰伦/蔡依林(指导老师)} → {蔡依/林俊杰(组长)} → {学生甲~丁(学生)}
INSERT INTO user_info
  (DB_ID, USER_CODE, USER_NAME, USER_PASSWORD, ROLE, MANAGER_CODE, STATUS, FIRST_LOGIN, CREATE_TIME, UPDATE_TIME, DELETE_FLAG)
VALUES
  (UUID(), 'NC_002', '陈思远', 'c33367701511b4f6020ec61ded352059', 1, NULL,     0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_001', '李雪',   'c33367701511b4f6020ec61ded352059', 2, 'NC_002', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_003', '周杰伦', 'c33367701511b4f6020ec61ded352059', 2, 'NC_002', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_004', '蔡依林', 'c33367701511b4f6020ec61ded352059', 2, 'NC_002', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_005', '蔡依',   'c33367701511b4f6020ec61ded352059', 3, 'NC_001', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_007', '林俊杰', 'c33367701511b4f6020ec61ded352059', 3, 'NC_003', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_008', '学生甲', 'c33367701511b4f6020ec61ded352059', 4, 'NC_005', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_009', '学生乙', 'c33367701511b4f6020ec61ded352059', 4, 'NC_005', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_010', '学生丙', 'c33367701511b4f6020ec61ded352059', 4, 'NC_007', 0, 0, NOW(), NOW(), 0),
  (UUID(), 'NC_011', '学生丁', 'c33367701511b4f6020ec61ded352059', 4, 'NC_007', 0, 0, NOW(), NOW(), 0);

-- 3) 常用查询
-- 3.1 按姓名登录校验（登录参数使用 userName 姓名）
SELECT DB_ID, USER_CODE, USER_NAME, USER_PASSWORD, ROLE, STATUS, FIRST_LOGIN
FROM user_info
WHERE USER_NAME = '陈思远' AND DELETE_FLAG = 0;

-- 3.2 按用户编码查询（日记等模块一律用 USER_CODE 作 WHERE）
SELECT * FROM user_info WHERE USER_CODE = 'U001' AND DELETE_FLAG = 0;

-- 3.3 重置密码（首次登录后把密码与 FIRST_LOGIN 一并更新）
UPDATE user_info
SET USER_PASSWORD = 'e10adc3949ba59abbe56e057f20f883e',
    FIRST_LOGIN   = 0,
    UPDATE_TIME   = NOW()
WHERE USER_CODE = 'U001';

-- 4) 逻辑删除（项目统一用 DELETE_FLAG，禁止物理删除）
UPDATE user_info SET DELETE_FLAG = 1, UPDATE_TIME = NOW() WHERE USER_CODE = 'U001';
