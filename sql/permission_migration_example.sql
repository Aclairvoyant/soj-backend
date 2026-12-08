-- 权限迁移配置脚本
-- 用于将硬编码的@AuthCheck迁移到动态权限系统
-- 执行前请先运行权限扫描API: POST /migration/scan

-- ===== 第一步：创建权限模块 =====

-- 用户管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('用户管理', 'user_manage', 0, 1, 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 题目管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('题目管理', 'question_manage', 0, 1, 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 帖子管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('帖子管理', 'post_manage', 0, 1, 3, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 比赛管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('比赛管理', 'contest_manage', 0, 1, 4, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 权限管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('权限管理', 'permission_manage', 0, 1, 5, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 消息管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('消息管理', 'message_manage', 0, 1, 6, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 公告管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('公告管理', 'announcement_manage', 0, 1, 7, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 题目集管理模块
INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time, is_delete) 
VALUES ('题目集管理', 'problemset_manage', 0, 1, 8, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- ===== 第二步：创建权限操作 =====

-- 用户管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看用户', 'view', (SELECT id FROM permission_module WHERE module_code = 'user_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('创建用户', 'create', (SELECT id FROM permission_module WHERE module_code = 'user_manage'), 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('编辑用户', 'edit', (SELECT id FROM permission_module WHERE module_code = 'user_manage'), 3, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('删除用户', 'delete', (SELECT id FROM permission_module WHERE module_code = 'user_manage'), 4, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 题目管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看题目', 'view', (SELECT id FROM permission_module WHERE module_code = 'question_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('创建题目', 'create', (SELECT id FROM permission_module WHERE module_code = 'question_manage'), 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('编辑题目', 'edit', (SELECT id FROM permission_module WHERE module_code = 'question_manage'), 3, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('删除题目', 'delete', (SELECT id FROM permission_module WHERE module_code = 'question_manage'), 4, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 帖子管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看帖子', 'view', (SELECT id FROM permission_module WHERE module_code = 'post_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('编辑帖子', 'edit', (SELECT id FROM permission_module WHERE module_code = 'post_manage'), 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('删除帖子', 'delete', (SELECT id FROM permission_module WHERE module_code = 'post_manage'), 3, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 比赛管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看比赛', 'view', (SELECT id FROM permission_module WHERE module_code = 'contest_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('创建比赛', 'create', (SELECT id FROM permission_module WHERE module_code = 'contest_manage'), 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('编辑比赛', 'edit', (SELECT id FROM permission_module WHERE module_code = 'contest_manage'), 3, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('删除比赛', 'delete', (SELECT id FROM permission_module WHERE module_code = 'contest_manage'), 4, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 权限管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看权限', 'view', (SELECT id FROM permission_module WHERE module_code = 'permission_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('编辑权限', 'edit', (SELECT id FROM permission_module WHERE module_code = 'permission_manage'), 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('创建角色', 'create_role', (SELECT id FROM permission_module WHERE module_code = 'permission_manage'), 3, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('删除角色', 'delete_role', (SELECT id FROM permission_module WHERE module_code = 'permission_manage'), 4, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('配置权限', 'config', (SELECT id FROM permission_module WHERE module_code = 'permission_manage'), 5, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('缓存管理', 'cache', (SELECT id FROM permission_module WHERE module_code = 'permission_manage'), 6, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 消息管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('发送消息', 'send', (SELECT id FROM permission_module WHERE module_code = 'message_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看统计', 'stats', (SELECT id FROM permission_module WHERE module_code = 'message_manage'), 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 公告管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看公告', 'view', (SELECT id FROM permission_module WHERE module_code = 'announcement_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('管理公告', 'manage', (SELECT id FROM permission_module WHERE module_code = 'announcement_manage'), 2, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- 题目集管理权限
INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time, is_delete) 
VALUES ('查看题目集', 'view', (SELECT id FROM permission_module WHERE module_code = 'problemset_manage'), 1, NOW(), NOW(), 0) 
ON DUPLICATE KEY UPDATE update_time = NOW();

-- ===== 第三步：为admin角色分配所有权限 =====

-- 为admin角色分配用户管理权限
INSERT INTO role_permission (role_id, action_id, create_time, update_time, is_delete)
SELECT 
    (SELECT id FROM role WHERE role_code = 'admin'),
    pa.id,
    NOW(),
    NOW(),
    0
FROM permission_action pa
INNER JOIN permission_module pm ON pa.module_id = pm.id
WHERE pm.module_code IN ('user_manage', 'question_manage', 'post_manage', 'contest_manage', 'permission_manage', 'message_manage', 'announcement_manage', 'problemset_manage')
AND NOT EXISTS (
    SELECT 1 FROM role_permission rp 
    WHERE rp.role_id = (SELECT id FROM role WHERE role_code = 'admin') 
    AND rp.action_id = pa.id
    AND rp.is_delete = 0
);

-- ===== 第四步：缓存预热 =====

-- 预热权限缓存
-- 注意：这需要调用后端API来完成缓存预热
-- POST /permission/cache/warmup

SELECT '权限迁移配置完成' as status;
SELECT '请执行以下步骤完成迁移:' as next_steps;
SELECT '1. 调用 POST /migration/scan 扫描代码' as step1;
SELECT '2. 执行生成的代码迁移脚本' as step2;
SELECT '3. 调用 POST /permission/cache/warmup 预热缓存' as step3;
SELECT '4. 测试权限功能是否正常' as step4;