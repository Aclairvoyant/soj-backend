package com.sjdddd.sojbackend.config;

import com.sjdddd.sojbackend.mapper.PermissionRoleMapper;
import com.sjdddd.sojbackend.mapper.PermissionModuleMapper;
import com.sjdddd.sojbackend.mapper.PermissionActionMapper;
import com.sjdddd.sojbackend.model.entity.PermissionRole;
import com.sjdddd.sojbackend.model.entity.PermissionModule;
import com.sjdddd.sojbackend.model.entity.PermissionAction;
import com.sjdddd.sojbackend.model.dto.permission.RolePermissionDTO;
import com.sjdddd.sojbackend.service.PermissionService;
import com.sjdddd.sojbackend.service.RoleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 权限系统初始化器
 * 在应用启动时自动检查权限数据完整性并预热权限缓存
 * 
 * @author sjdddd
 */
@Component
@Slf4j
@Order(100) // 确保在数据源初始化之后执行
public class PermissionSystemInitializer implements ApplicationRunner {

    @Resource
    private PermissionService permissionService;

    @Resource
    private RoleService roleService;

    @Resource
    private PermissionRoleMapper permissionRoleMapper;

    @Resource
    private PermissionModuleMapper permissionModuleMapper;

    @Resource
    private PermissionActionMapper permissionActionMapper;

    @Resource
    private javax.sql.DataSource permissionDataSource;

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        try {
            log.info("========== 权限系统启动初始化开始 ==========");
            
            org.springframework.jdbc.datasource.init.ResourceDatabasePopulator populator =
                    new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                            new org.springframework.core.io.ClassPathResource("db/migration/distributed_permissions.sql"));
            populator.execute(permissionDataSource);

            // 1. 检查权限数据完整性
            checkPermissionDataIntegrity();
            
            // 2. 验证权限配置
            validatePermissionConfiguration();
            
            // 3. 预热权限缓存
            warmUpPermissionCache();
            
            // 4. 输出系统状态
            printPermissionSystemStatus();
            
            log.info("========== 权限系统启动初始化完成 ==========");
        } catch (Exception e) {
            log.error("权限系统初始化失败，应用可能无法正常工作", e);
            // 不抛出异常，避免影响应用启动
        }
    }

    /**
     * 检查权限数据完整性
     */
    private void checkPermissionDataIntegrity() {
        try {
            log.info("开始检查权限数据完整性...");
            
            // 检查角色数据
            List<PermissionRole> roles = permissionRoleMapper.selectList(null);
            if (roles == null || roles.isEmpty()) {
                log.warn("权限角色表为空，可能需要执行数据迁移脚本");
                return;
            }
            
            // 检查模块数据
            List<PermissionModule> modules = permissionModuleMapper.selectList(null);
            if (modules == null || modules.isEmpty()) {
                log.warn("权限模块表为空，可能需要执行数据迁移脚本");
                return;
            }
            
            // 检查操作数据
            List<PermissionAction> actions = permissionActionMapper.selectList(null);
            if (actions == null || actions.isEmpty()) {
                log.warn("权限操作表为空，可能需要执行数据迁移脚本");
                return;
            }
            
            log.info("权限数据完整性检查通过 - 角色数:{}, 模块数:{}, 操作数:{}", 
                roles.size(), modules.size(), actions.size());
                
        } catch (Exception e) {
            log.error("权限数据完整性检查失败", e);
        }
    }

    /**
     * 验证权限配置
     */
    private void validatePermissionConfiguration() {
        try {
            log.info("开始验证权限配置...");
            
            // 检查每个角色的权限配置
            List<PermissionRole> roles = permissionRoleMapper.selectList(null);
            for (PermissionRole role : roles) {
                try {
                    RolePermissionDTO rolePermissions = roleService.getRolePermissions(role.getRoleCode());
                    List<String> permissions = rolePermissions != null ? rolePermissions.getPermissionCodes() : null;
                    int permissionCount = permissions != null ? permissions.size() : 0;
                    log.info("角色 [{}] 配置权限数: {}", role.getRoleName(), permissionCount);
                    
                    if ("super_admin".equals(role.getRoleCode()) && permissionCount == 0) {
                        log.warn("超级管理员角色未配置任何权限，这可能是配置错误");
                    }
                } catch (Exception e) {
                    log.error("验证角色 [{}] 权限配置失败", role.getRoleName(), e);
                }
            }
            
            log.info("权限配置验证完成");
            
        } catch (Exception e) {
            log.error("权限配置验证失败", e);
        }
    }

    /**
     * 预热权限缓存
     */
    private void warmUpPermissionCache() {
        try {
            log.info("开始预热权限缓存...");
            
            // 调用权限服务的缓存预热方法
            permissionService.warmUpPermissionCache();
            
            // 获取缓存统计信息
            Map<String, Object> cacheStats = permissionService.getPermissionCacheStats();
            log.info("权限缓存预热完成，缓存统计: {}", cacheStats);
            
        } catch (Exception e) {
            log.error("权限缓存预热失败", e);
        }
    }

    /**
     * 输出权限系统状态
     */
    private void printPermissionSystemStatus() {
        try {
            log.info("========== 权限系统状态报告 ==========");
            
            // 统计角色信息
            List<PermissionRole> roles = permissionRoleMapper.selectList(null);
            log.info("系统角色统计:");
            for (PermissionRole role : roles) {
                log.info("  - {} ({}): 级别 {}", role.getRoleName(), role.getRoleCode(), role.getRoleLevel());
            }
            
            // 统计模块信息
            List<PermissionModule> modules = permissionModuleMapper.selectList(null);
            log.info("权限模块统计: 共 {} 个模块", modules.size());
            for (PermissionModule module : modules) {
                log.info("  - {} ({})", module.getModuleName(), module.getModuleCode());
            }
            
            // 统计操作信息
            List<PermissionAction> actions = permissionActionMapper.selectList(null);
            log.info("权限操作统计: 共 {} 个操作", actions.size());
            
            // 缓存状态
            try {
                Map<String, Object> cacheStats = permissionService.getPermissionCacheStats();
                log.info("权限缓存状态: {}", cacheStats);
            } catch (Exception e) {
                log.warn("获取权限缓存状态失败: {}", e.getMessage());
            }
            
            log.info("========== 权限系统状态报告结束 ==========");
            
        } catch (Exception e) {
            log.error("输出权限系统状态失败", e);
        }
    }
}