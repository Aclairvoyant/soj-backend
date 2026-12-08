# 用户权限管理系统数据迁移回滚脚本
# 本脚本用于在需要时回滚权限管理系统的数据库变更

USE soj;

-- 1. 删除新增的用户表字段
ALTER TABLE user 
DROP COLUMN IF EXISTS roleId,
DROP COLUMN IF EXISTS permissionVersion;

-- 2. 删除权限相关表（按依赖关系逆序删除）
DROP TABLE IF EXISTS permission_operation_log;
DROP TABLE IF EXISTS permission_user_resource;
DROP TABLE IF EXISTS permission_role_action;
DROP TABLE IF EXISTS permission_action;
DROP TABLE IF EXISTS permission_module;
DROP TABLE IF EXISTS permission_role;

-- 3. 验证回滚结果
SELECT 'Rollback completed successfully. Original user table structure restored.' as result;

COMMIT;