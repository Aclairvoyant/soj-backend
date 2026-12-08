-- DJ-37: 可在已有库重复执行；完整操作码与前端 distributedAccess.ts 一致。
INSERT IGNORE INTO permission_module (moduleName,moduleCode,description,sortOrder)
VALUES ('分布式判题管理','distributed_manage','节点、队列、监控与系统配置',6);
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '查看节点','distributed:node:view',m.id,'查看节点' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:node:view');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '管理节点','distributed:node:manage',m.id,'管理节点' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:node:manage');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '配置节点','distributed:node:config',m.id,'配置节点' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:node:config');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '查看负载均衡','distributed:loadbalance:view',m.id,'查看负载均衡' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:loadbalance:view');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '配置负载均衡','distributed:loadbalance:config',m.id,'配置负载均衡' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:loadbalance:config');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '查看队列','distributed:queue:view',m.id,'查看队列' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:queue:view');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '管理队列','distributed:queue:manage',m.id,'管理队列' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:queue:manage');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '查看系统配置','distributed:system:view',m.id,'查看系统配置' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:system:view');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '管理系统配置','distributed:system:manage',m.id,'管理系统配置' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:system:manage');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '查看监控','distributed:monitor:view',m.id,'查看监控' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:monitor:view');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '管理监控','distributed:monitor:manage',m.id,'管理监控' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:monitor:manage');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '查看告警','distributed:alert:view',m.id,'查看告警' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:alert:view');
INSERT INTO permission_action (actionName,actionCode,moduleId,description)
SELECT '处理告警','distributed:alert:handle',m.id,'处理告警' FROM permission_module m
WHERE m.moduleCode='distributed_manage' AND NOT EXISTS
(SELECT 1 FROM permission_action a WHERE a.moduleId=m.id AND a.actionCode='distributed:alert:handle');
INSERT IGNORE INTO permission_role_action (roleId,actionId)
SELECT r.id,a.id FROM permission_role r JOIN permission_action a JOIN permission_module m ON a.moduleId=m.id
WHERE r.roleCode='super_admin' AND m.moduleCode='distributed_manage' AND a.isDelete=0;
UPDATE user u JOIN permission_role r ON r.roleCode='super_admin'
SET u.roleId=r.id WHERE u.userRole='super_admin' AND u.roleId IS NULL;
