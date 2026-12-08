# 用户权限管理系统数据初始化脚本
# 本脚本用于初始化权限管理系统的基础数据，确保与现有系统的兼容性


-- 开始事务
START TRANSACTION;

-- 1. 验证现有用户表结构
SELECT 'Checking existing user table structure...' as status;

-- 2. 检查是否已经存在权限相关字段
SET @roleId_exists = (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS 
    WHERE TABLE_SCHEMA = DATABASE() 
    AND TABLE_NAME = 'user' 
    AND COLUMN_NAME = 'roleId'
);

-- 3. 如果字段不存在，则添加
SET @sql = IF(@roleId_exists = 0, 
    'ALTER TABLE user ADD COLUMN roleId BIGINT COMMENT "角色ID", ADD COLUMN permissionVersion INT DEFAULT 1 COMMENT "权限版本号(用于缓存失效)", ADD INDEX idx_role_id (roleId);',
    'SELECT "roleId column already exists" as status;'
);

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 4. 数据迁移：统计现有用户角色分布
SELECT 
    userRole,
    COUNT(*) as user_count,
    CONCAT(ROUND(COUNT(*) * 100.0 / (SELECT COUNT(*) FROM user WHERE isDelete = 0), 2), '%') as percentage
FROM user 
WHERE isDelete = 0 
GROUP BY userRole
ORDER BY user_count DESC;

-- 5. 执行用户角色数据迁移
UPDATE user u
SET u.roleId = (
    SELECT pr.id 
    FROM permission_role pr 
    WHERE (
        (u.userRole = 'super_admin' AND pr.roleCode = 'super_admin') OR
        (u.userRole = 'admin' AND pr.roleCode = 'admin') OR
        (u.userRole = 'user' AND pr.roleCode = 'user') OR
        (u.userRole = 'ban' AND pr.roleCode = 'ban')
    )
)
WHERE u.roleId IS NULL AND u.isDelete = 0;

-- 6. 验证迁移结果
SELECT 
    u.userRole as old_role,
    pr.roleCode as new_role,
    pr.roleName as new_role_name,
    COUNT(*) as migrated_count
FROM user u
JOIN permission_role pr ON u.roleId = pr.id
WHERE u.isDelete = 0
GROUP BY u.userRole, pr.roleCode, pr.roleName
ORDER BY migrated_count DESC;

-- 7. 检查未迁移的用户
SELECT 
    COUNT(*) as unmigrated_users,
    GROUP_CONCAT(DISTINCT userRole) as unmigrated_roles
FROM user 
WHERE roleId IS NULL AND isDelete = 0;

-- 8. 创建默认超级管理员（手动指定）
-- 注意：这里需要根据实际情况手动修改用户账号
-- 建议在生产环境中手动执行以下语句，替换'your_admin_account'为实际管理员账号
/*
UPDATE user 
SET roleId = (SELECT id FROM permission_role WHERE roleCode = 'super_admin')
WHERE userAccount = 'your_admin_account' AND isDelete = 0;
*/

-- 9. 验证权限系统完整性
SELECT 'Verifying permission system integrity...' as status;

-- 检查角色数量
SELECT COUNT(*) as total_roles FROM permission_role WHERE isDelete = 0;

-- 检查模块数量
SELECT COUNT(*) as total_modules FROM permission_module WHERE isDelete = 0;

-- 检查操作数量
SELECT COUNT(*) as total_actions FROM permission_action WHERE isDelete = 0;

-- 检查角色权限关联数量
SELECT 
    pr.roleName,
    COUNT(pra.actionId) as permission_count
FROM permission_role pr
LEFT JOIN permission_role_action pra ON pr.id = pra.roleId
WHERE pr.isDelete = 0
GROUP BY pr.id, pr.roleName
ORDER BY permission_count DESC;

-- 10. 输出迁移总结
SELECT 
    'Data migration completed successfully!' as result,
    (SELECT COUNT(*) FROM user WHERE roleId IS NOT NULL AND isDelete = 0) as migrated_users,
    (SELECT COUNT(*) FROM permission_role WHERE isDelete = 0) as total_roles,
    (SELECT COUNT(*) FROM permission_module WHERE isDelete = 0) as total_modules,
    (SELECT COUNT(*) FROM permission_action WHERE isDelete = 0) as total_actions,
    NOW() as migration_time;

-- 提交事务
COMMIT;

-- 11. 建议的后续操作
SELECT 'Next steps:' as reminder;
SELECT '1. Manually assign super_admin role to appropriate administrators' as step1;
SELECT '2. Test permission checking with existing @AuthCheck annotations' as step2;
SELECT '3. Verify user login and basic functionality' as step3;
SELECT '4. Deploy backend entity classes and services' as step4;