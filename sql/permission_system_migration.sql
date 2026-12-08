# 用户权限管理系统完整迁移脚本
# 版本: 1.0
# 创建日期: 2024-12-28
# 说明: 完整的权限管理系统数据库迁移脚本，包含表结构创建、数据初始化和现有数据迁移

-- 切换到soj数据库
USE soj;

-- 开始事务
START TRANSACTION;

-- ============================================================================
-- 第一部分：权限管理系统表结构创建
-- ============================================================================

SELECT 'Starting permission system migration...' as status;

-- 1. 权限角色表 (permission_role)
CREATE TABLE IF NOT EXISTS permission_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    roleName VARCHAR(50) NOT NULL COMMENT '角色名称',
    roleCode VARCHAR(50) NOT NULL UNIQUE COMMENT '角色代码',
    roleLevel INT NOT NULL COMMENT '角色级别(数字越大权限越高)',
    description VARCHAR(255) COMMENT '角色描述',
    status TINYINT DEFAULT 1 COMMENT '状态(0:禁用,1:启用)',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updateTime DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    isDelete TINYINT DEFAULT 0 COMMENT '是否删除',
    INDEX idx_role_code (roleCode),
    INDEX idx_role_level (roleLevel),
    INDEX idx_status (status),
    INDEX idx_is_delete (isDelete)
) COMMENT '权限角色表' COLLATE = utf8mb4_unicode_ci;

-- 2. 权限模块表 (permission_module)
CREATE TABLE IF NOT EXISTS permission_module (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    moduleName VARCHAR(100) NOT NULL COMMENT '模块名称',
    moduleCode VARCHAR(100) NOT NULL UNIQUE COMMENT '模块代码',
    parentId BIGINT DEFAULT 0 COMMENT '父模块ID',
    moduleLevel INT DEFAULT 1 COMMENT '模块层级',
    sortOrder INT DEFAULT 0 COMMENT '排序序号',
    description VARCHAR(255) COMMENT '模块描述',
    status TINYINT DEFAULT 1 COMMENT '状态(0:禁用,1:启用)',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updateTime DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    isDelete TINYINT DEFAULT 0 COMMENT '是否删除',
    INDEX idx_module_code (moduleCode),
    INDEX idx_parent_id (parentId),
    INDEX idx_status (status),
    INDEX idx_is_delete (isDelete)
) COMMENT '权限模块表' COLLATE = utf8mb4_unicode_ci;

-- 3. 权限操作表 (permission_action)
CREATE TABLE IF NOT EXISTS permission_action (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    actionName VARCHAR(100) NOT NULL COMMENT '操作名称',
    actionCode VARCHAR(100) NOT NULL COMMENT '操作代码',
    moduleId BIGINT NOT NULL COMMENT '所属模块ID',
    description VARCHAR(255) COMMENT '操作描述',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updateTime DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    isDelete TINYINT DEFAULT 0 COMMENT '是否删除',
    INDEX idx_action_code (actionCode),
    INDEX idx_module_id (moduleId),
    INDEX idx_is_delete (isDelete),
    UNIQUE KEY uk_module_action (moduleId, actionCode),
    FOREIGN KEY (moduleId) REFERENCES permission_module(id) ON DELETE CASCADE
) COMMENT '权限操作表' COLLATE = utf8mb4_unicode_ci;

-- 4. 角色权限关联表 (permission_role_action)
CREATE TABLE IF NOT EXISTS permission_role_action (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    roleId BIGINT NOT NULL COMMENT '角色ID',
    actionId BIGINT NOT NULL COMMENT '操作ID',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updateTime DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_role_action (roleId, actionId),
    INDEX idx_role_id (roleId),
    INDEX idx_action_id (actionId),
    FOREIGN KEY (roleId) REFERENCES permission_role(id) ON DELETE CASCADE,
    FOREIGN KEY (actionId) REFERENCES permission_action(id) ON DELETE CASCADE
) COMMENT '角色权限关联表' COLLATE = utf8mb4_unicode_ci;

-- 5. 用户资源权限表 (permission_user_resource)
CREATE TABLE IF NOT EXISTS permission_user_resource (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    userId BIGINT NOT NULL COMMENT '用户ID',
    resourceType VARCHAR(50) NOT NULL COMMENT '资源类型(question,contest,post等)',
    resourceId BIGINT NOT NULL COMMENT '资源ID',
    actionCode VARCHAR(100) NOT NULL COMMENT '操作代码',
    granted TINYINT DEFAULT 1 COMMENT '是否授权(0:拒绝,1:允许)',
    expireTime DATETIME COMMENT '过期时间',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updateTime DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    isDelete TINYINT DEFAULT 0 COMMENT '是否删除',
    INDEX idx_user_resource (userId, resourceType, resourceId),
    INDEX idx_action_code (actionCode),
    INDEX idx_expire_time (expireTime),
    INDEX idx_is_delete (isDelete),
    FOREIGN KEY (userId) REFERENCES user(id) ON DELETE CASCADE
) COMMENT '用户资源权限表' COLLATE = utf8mb4_unicode_ci;

-- 6. 权限操作日志表 (permission_operation_log)
CREATE TABLE IF NOT EXISTS permission_operation_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    operatorId BIGINT NOT NULL COMMENT '操作人ID',
    operatorName VARCHAR(100) NOT NULL COMMENT '操作人姓名',
    operationType VARCHAR(50) NOT NULL COMMENT '操作类型',
    targetType VARCHAR(50) NOT NULL COMMENT '目标类型(user,role,permission)',
    targetId BIGINT COMMENT '目标ID',
    targetName VARCHAR(100) COMMENT '目标名称',
    operationDetails JSON COMMENT '操作详情(json格式)',
    operationResult TINYINT NOT NULL COMMENT '操作结果(0:失败,1:成功)',
    errorMessage VARCHAR(500) COMMENT '错误信息',
    clientIp VARCHAR(50) COMMENT '客户端IP',
    userAgent VARCHAR(500) COMMENT '用户代理',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_operator_id (operatorId),
    INDEX idx_operation_type (operationType),
    INDEX idx_target_type (targetType),
    INDEX idx_create_time (createTime),
    INDEX idx_operation_result (operationResult),
    FOREIGN KEY (operatorId) REFERENCES user(id) ON DELETE CASCADE
) COMMENT '权限操作日志表' COLLATE = utf8mb4_unicode_ci;

SELECT 'Permission tables created successfully' as status;

-- ============================================================================
-- 第二部分：修改现有用户表结构
-- ============================================================================

-- 检查是否已经存在权限相关字段
SET @roleId_exists = (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS 
    WHERE TABLE_SCHEMA = 'soj' 
    AND TABLE_NAME = 'user' 
    AND COLUMN_NAME = 'roleId'
);

-- 如果字段不存在，则添加
SET @sql = IF(@roleId_exists = 0, 
    'ALTER TABLE user ADD COLUMN roleId BIGINT COMMENT "角色ID", ADD COLUMN permissionVersion INT DEFAULT 1 COMMENT "权限版本号(用于缓存失效)", ADD INDEX idx_role_id (roleId);',
    'SELECT "roleId column already exists" as status;'
);

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SELECT 'User table structure updated' as status;

-- ============================================================================
-- 第三部分：初始化权限基础数据
-- ============================================================================

-- 清理可能存在的旧数据（如果表为空或者是全新安装）
DELETE FROM permission_role_action WHERE id > 0;
DELETE FROM permission_action WHERE id > 0;
DELETE FROM permission_module WHERE id > 0;
DELETE FROM permission_role WHERE id > 0;

-- 重置自增ID
ALTER TABLE permission_role AUTO_INCREMENT = 1;
ALTER TABLE permission_module AUTO_INCREMENT = 1;
ALTER TABLE permission_action AUTO_INCREMENT = 1;
ALTER TABLE permission_role_action AUTO_INCREMENT = 1;

-- 初始化权限角色数据
INSERT INTO permission_role (roleName, roleCode, roleLevel, description) VALUES
('超级管理员', 'super_admin', 4, '系统最高权限角色，拥有所有功能的完全控制权'),
('管理员', 'admin', 3, '系统管理员角色，可以管理用户、题目、竞赛等'),
('普通用户', 'user', 2, '普通用户角色，可以参与题目练习和竞赛'),
('封禁用户', 'ban', 1, '被封禁用户角色，权限受限');

-- 初始化权限模块数据
INSERT INTO permission_module (moduleName, moduleCode, description, sortOrder) VALUES
('用户管理', 'user_manage', '用户信息管理，包括用户的增删改查、角色分配等', 1),
('题目管理', 'question_manage', '题目相关管理，包括题目的创建、编辑、删除、审核等', 2),
('竞赛管理', 'contest_manage', '竞赛相关管理，包括竞赛的创建、编辑、删除、监控等', 3),
('帖子管理', 'post_manage', '帖子内容管理，包括帖子的审核、删除、置顶等', 4),
('系统管理', 'system_manage', '系统配置管理，包括公告、消息、权限配置等', 5);

-- 初始化权限操作数据
INSERT INTO permission_action (actionName, actionCode, moduleId, description) VALUES
-- 用户管理模块操作
('查看用户', 'view', 1, '查看用户列表和详细信息'),
('创建用户', 'create', 1, '创建新用户账号'),
('编辑用户', 'edit', 1, '编辑用户基本信息'),
('删除用户', 'delete', 1, '删除用户账号'),
('管理权限', 'manage_permission', 1, '管理用户权限和角色'),

-- 题目管理模块操作
('查看题目', 'view', 2, '查看题目列表和详细信息'),
('创建题目', 'create', 2, '创建新题目'),
('编辑题目', 'edit', 2, '编辑题目内容和配置'),
('删除题目', 'delete', 2, '删除题目'),
('审核题目', 'audit', 2, '审核题目发布状态'),

-- 竞赛管理模块操作
('查看竞赛', 'view', 3, '查看竞赛列表和详细信息'),
('创建竞赛', 'create', 3, '创建新竞赛'),
('编辑竞赛', 'edit', 3, '编辑竞赛配置和题目'),
('删除竞赛', 'delete', 3, '删除竞赛'),
('管理竞赛', 'manage', 3, '管理竞赛进行过程和排名'),

-- 帖子管理模块操作
('查看帖子', 'view', 4, '查看帖子列表和内容'),
('创建帖子', 'create', 4, '创建新帖子'),
('编辑帖子', 'edit', 4, '编辑帖子内容'),
('删除帖子', 'delete', 4, '删除帖子'),
('审核帖子', 'audit', 4, '审核帖子发布状态'),

-- 系统管理模块操作
('查看配置', 'view', 5, '查看系统配置信息'),
('修改配置', 'edit', 5, '修改系统配置'),
('发送通知', 'send_notice', 5, '发送系统通知和公告'),
('查看日志', 'view_log', 5, '查看系统操作日志'),
('权限管理', 'permission_admin', 5, '管理系统权限配置');

SELECT 'Permission data initialized successfully' as status;

-- ============================================================================
-- 第四部分：初始化角色权限关联
-- ============================================================================

-- 超级管理员拥有所有权限
INSERT INTO permission_role_action (roleId, actionId)
SELECT r.id, a.id 
FROM permission_role r, permission_action a 
WHERE r.roleCode = 'super_admin';

-- 管理员权限配置（除了最高级权限管理外的大部分权限）
INSERT INTO permission_role_action (roleId, actionId)
SELECT r.id, a.id 
FROM permission_role r, permission_action a, permission_module m
WHERE r.roleCode = 'admin' 
  AND a.moduleId = m.id 
  AND (
    -- 用户管理：查看、编辑
    (m.moduleCode = 'user_manage' AND a.actionCode IN ('view', 'edit'))
    -- 题目管理：全部权限
    OR (m.moduleCode = 'question_manage')
    -- 竞赛管理：全部权限
    OR (m.moduleCode = 'contest_manage')
    -- 帖子管理：全部权限
    OR (m.moduleCode = 'post_manage')
    -- 系统管理：查看配置、发送通知、查看日志
    OR (m.moduleCode = 'system_manage' AND a.actionCode IN ('view', 'send_notice', 'view_log'))
  );

-- 普通用户权限配置（基础查看权限）
INSERT INTO permission_role_action (roleId, actionId)
SELECT r.id, a.id 
FROM permission_role r, permission_action a, permission_module m
WHERE r.roleCode = 'user' 
  AND a.moduleId = m.id 
  AND (
    -- 题目管理：查看题目
    (m.moduleCode = 'question_manage' AND a.actionCode = 'view')
    -- 竞赛管理：查看竞赛
    OR (m.moduleCode = 'contest_manage' AND a.actionCode = 'view')
    -- 帖子管理：查看、创建帖子
    OR (m.moduleCode = 'post_manage' AND a.actionCode IN ('view', 'create'))
  );

-- 封禁用户无权限（ban角色不分配任何权限）

SELECT 'Role permissions configured successfully' as status;

-- ============================================================================
-- 第五部分：现有用户数据迁移
-- ============================================================================

-- 统计现有用户角色分布
SELECT 
    '=== 现有用户角色分布 ===' as info,
    userRole,
    COUNT(*) as user_count,
    CONCAT(ROUND(COUNT(*) * 100.0 / (SELECT COUNT(*) FROM user WHERE isDelete = 0), 2), '%') as percentage
FROM user 
WHERE isDelete = 0 
GROUP BY userRole
ORDER BY user_count DESC;

-- 执行用户角色数据迁移
UPDATE user u
SET u.roleId = (
    SELECT pr.id 
    FROM permission_role pr 
    WHERE (
        (u.userRole = 'admin' AND pr.roleCode = 'admin') OR
        (u.userRole = 'user' AND pr.roleCode = 'user') OR
        (u.userRole = 'ban' AND pr.roleCode = 'ban')
    )
),
u.permissionVersion = 1
WHERE u.isDelete = 0;

-- 验证迁移结果
SELECT 
    '=== 迁移结果验证 ===' as info,
    u.userRole as old_role,
    pr.roleCode as new_role,
    pr.roleName as new_role_name,
    COUNT(*) as migrated_count
FROM user u
JOIN permission_role pr ON u.roleId = pr.id
WHERE u.isDelete = 0
GROUP BY u.userRole, pr.roleCode, pr.roleName
ORDER BY migrated_count DESC;

-- 检查未迁移的用户
SELECT 
    '=== 未迁移用户检查 ===' as info,
    COUNT(*) as unmigrated_users,
    GROUP_CONCAT(DISTINCT userRole) as unmigrated_roles
FROM user 
WHERE roleId IS NULL AND isDelete = 0;

SELECT 'User data migration completed' as status;

-- ============================================================================
-- 第六部分：系统完整性验证
-- ============================================================================

-- 检查角色数量
SELECT '=== 系统完整性验证 ===' as info;
SELECT 'Total roles:' as metric, COUNT(*) as count FROM permission_role WHERE isDelete = 0;
SELECT 'Total modules:' as metric, COUNT(*) as count FROM permission_module WHERE isDelete = 0;
SELECT 'Total actions:' as metric, COUNT(*) as count FROM permission_action WHERE isDelete = 0;

-- 检查角色权限关联数量
SELECT 
    '=== 角色权限统计 ===' as info,
    pr.roleName,
    pr.roleCode,
    COUNT(pra.actionId) as permission_count
FROM permission_role pr
LEFT JOIN permission_role_action pra ON pr.id = pra.roleId
WHERE pr.isDelete = 0
GROUP BY pr.id, pr.roleName, pr.roleCode
ORDER BY permission_count DESC;

-- ============================================================================
-- 第七部分：迁移总结和后续操作提示
-- ============================================================================

-- 输出迁移总结
SELECT 
    '=== 迁移总结 ===' as summary,
    'Permission system migration completed successfully!' as result,
    (SELECT COUNT(*) FROM user WHERE roleId IS NOT NULL AND isDelete = 0) as migrated_users,
    (SELECT COUNT(*) FROM permission_role WHERE isDelete = 0) as total_roles,
    (SELECT COUNT(*) FROM permission_module WHERE isDelete = 0) as total_modules,
    (SELECT COUNT(*) FROM permission_action WHERE isDelete = 0) as total_actions,
    (SELECT COUNT(*) FROM permission_role_action) as total_role_permissions,
    NOW() as migration_time;

-- 建议的后续手动操作
SELECT '=== 后续必需操作 ===' as next_steps;
SELECT '1. 手动指定超级管理员账号' as step;
SELECT 'UPDATE user SET roleId = (SELECT id FROM permission_role WHERE roleCode = "super_admin") WHERE userAccount = "your_admin_account";' as example_sql;
SELECT '2. 重启应用以激活权限系统' as step2;
SELECT '3. 测试现有@AuthCheck注解功能' as step3;
SELECT '4. 验证用户登录和基本功能' as step4;

-- 提交事务
COMMIT;

SELECT 'Permission system migration completed successfully!' as final_status;