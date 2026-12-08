# 用户权限管理系统回滚脚本
# 版本: 1.0
# 创建日期: 2024-12-28
# 说明: 用于回滚权限管理系统的所有数据库更改，恢复到原始状态

-- 切换到soj数据库
USE soj;

-- 开始事务
START TRANSACTION;

SELECT '开始权限系统回滚...' as status;

-- ============================================================================
-- 第一部分：数据备份检查
-- ============================================================================

-- 检查是否有现有的权限数据需要备份
SELECT '检查现有权限数据...' as info;

-- 统计权限相关数据
SELECT 
    '权限角色数:' as type, COUNT(*) as count 
FROM permission_role WHERE isDelete = 0
UNION ALL
SELECT 
    '权限模块数:' as type, COUNT(*) as count 
FROM permission_module WHERE isDelete = 0
UNION ALL
SELECT 
    '权限操作数:' as type, COUNT(*) as count 
FROM permission_action WHERE isDelete = 0
UNION ALL
SELECT 
    '角色权限关联数:' as type, COUNT(*) as count 
FROM permission_role_action
UNION ALL
SELECT 
    '用户资源权限数:' as type, COUNT(*) as count 
FROM permission_user_resource WHERE isDelete = 0
UNION ALL
SELECT 
    '权限操作日志数:' as type, COUNT(*) as count 
FROM permission_operation_log;

-- 统计已迁移的用户数
SELECT 
    '已迁移用户数:' as type, 
    COUNT(*) as count 
FROM user 
WHERE roleId IS NOT NULL AND isDelete = 0;

-- ============================================================================
-- 第二部分：清理权限相关数据
-- ============================================================================

SELECT '开始清理权限数据...' as status;

-- 清理用户资源权限表
DELETE FROM permission_user_resource WHERE id > 0;
SELECT '清理用户资源权限表完成' as status;

-- 清理权限操作日志表
DELETE FROM permission_operation_log WHERE id > 0;
SELECT '清理权限操作日志表完成' as status;

-- 清理角色权限关联表
DELETE FROM permission_role_action WHERE id > 0;
SELECT '清理角色权限关联表完成' as status;

-- 清理权限操作表
DELETE FROM permission_action WHERE id > 0;
SELECT '清理权限操作表完成' as status;

-- 清理权限模块表
DELETE FROM permission_module WHERE id > 0;
SELECT '清理权限模块表完成' as status;

-- 清理权限角色表
DELETE FROM permission_role WHERE id > 0;
SELECT '清理权限角色表完成' as status;

-- ============================================================================
-- 第三部分：删除权限相关表
-- ============================================================================

SELECT '开始删除权限表...' as status;

-- 删除表（按依赖关系逆序删除）
DROP TABLE IF EXISTS permission_operation_log;
SELECT '删除权限操作日志表完成' as status;

DROP TABLE IF EXISTS permission_user_resource;
SELECT '删除用户资源权限表完成' as status;

DROP TABLE IF EXISTS permission_role_action;
SELECT '删除角色权限关联表完成' as status;

DROP TABLE IF EXISTS permission_action;
SELECT '删除权限操作表完成' as status;

DROP TABLE IF EXISTS permission_module;
SELECT '删除权限模块表完成' as status;

DROP TABLE IF EXISTS permission_role;
SELECT '删除权限角色表完成' as status;

-- ============================================================================
-- 第四部分：恢复用户表原始结构
-- ============================================================================

SELECT '开始恢复用户表结构...' as status;

-- 检查用户表是否存在权限相关字段
SET @roleId_exists = (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS 
    WHERE TABLE_SCHEMA = 'soj' 
    AND TABLE_NAME = 'user' 
    AND COLUMN_NAME = 'roleId'
);

SET @permissionVersion_exists = (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS 
    WHERE TABLE_SCHEMA = 'soj' 
    AND TABLE_NAME = 'user' 
    AND COLUMN_NAME = 'permissionVersion'
);

-- 删除权限相关字段
SET @sql = '';

IF @roleId_exists > 0 THEN
    SET @sql = CONCAT(@sql, 'ALTER TABLE user DROP COLUMN roleId;');
END IF;

IF @permissionVersion_exists > 0 THEN
    SET @sql = CONCAT(@sql, 'ALTER TABLE user DROP COLUMN permissionVersion;');
END IF;

-- 执行SQL语句
IF LENGTH(@sql) > 0 THEN
    SET @sql = CONCAT(@sql, 'SELECT "用户表权限字段删除完成" as status;');
    PREPARE stmt FROM @sql;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
ELSE
    SELECT '用户表无需修改' as status;
END IF;

-- ============================================================================
-- 第五部分：验证回滚结果
-- ============================================================================

SELECT '开始验证回滚结果...' as status;

-- 检查权限表是否已完全删除
SELECT 
    'permission_role' as table_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.TABLES 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'permission_role'
UNION ALL
SELECT 
    'permission_module' as table_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.TABLES 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'permission_module'
UNION ALL
SELECT 
    'permission_action' as table_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.TABLES 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'permission_action'
UNION ALL
SELECT 
    'permission_role_action' as table_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.TABLES 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'permission_role_action'
UNION ALL
SELECT 
    'permission_user_resource' as table_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.TABLES 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'permission_user_resource'
UNION ALL
SELECT 
    'permission_operation_log' as table_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.TABLES 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'permission_operation_log';

-- 检查用户表权限字段是否已删除
SELECT 
    'roleId' as column_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.COLUMNS 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'user' AND COLUMN_NAME = 'roleId'
UNION ALL
SELECT 
    'permissionVersion' as column_name,
    COUNT(*) as exists_count
FROM INFORMATION_SCHEMA.COLUMNS 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'user' AND COLUMN_NAME = 'permissionVersion';

-- 检查用户表当前结构
SELECT '=== 用户表当前字段 ===' as info;
SELECT 
    COLUMN_NAME as field_name,
    DATA_TYPE as data_type,
    IS_NULLABLE as nullable,
    COLUMN_DEFAULT as default_value
FROM INFORMATION_SCHEMA.COLUMNS 
WHERE TABLE_SCHEMA = 'soj' AND TABLE_NAME = 'user'
ORDER BY ORDINAL_POSITION;

-- ============================================================================
-- 第六部分：回滚总结
-- ============================================================================

SELECT 
    '=== 回滚总结 ===' as summary,
    'Permission system rollback completed successfully!' as result,
    (SELECT COUNT(*) FROM user WHERE isDelete = 0) as total_users,
    'All permission tables and fields have been removed' as cleanup_status,
    NOW() as rollback_time;

-- 后续操作提示
SELECT '=== 后续操作提示 ===' as next_steps;
SELECT '1. 重启应用服务器' as step1;
SELECT '2. 确认现有@AuthCheck注解使用原有userRole字段' as step2;
SELECT '3. 测试用户登录和权限检查功能' as step3;
SELECT '4. 如需重新安装权限系统，请执行permission_system_migration.sql' as step4;

-- 提交事务
COMMIT;

SELECT 'Permission system rollback completed successfully!' as final_status;