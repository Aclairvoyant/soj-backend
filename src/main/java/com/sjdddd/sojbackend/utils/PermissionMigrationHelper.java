package com.sjdddd.sojbackend.utils;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 权限迁移助手工具类
 * 用于将硬编码的@AuthCheck注解迁移到动态权限系统@PermissionCheck
 *
 * @author sjdddd
 */
@Component
@Slf4j
public class PermissionMigrationHelper {

    /**
     * 扫描项目中所有使用@AuthCheck的方法
     */
    public void scanAuthCheckUsage() {
        log.info("开始扫描项目中的@AuthCheck使用情况...");
        
        String projectPath = System.getProperty("user.dir");
        String controllerPath;
        
        // 判断当前运行目录，适配不同的启动方式
        if (projectPath.endsWith("soj-backend")) {
            // 从 soj-backend 目录启动
            controllerPath = projectPath + "/src/main/java/com/sjdddd/sojbackend/controller";
        } else {
            // 从项目根目录启动
            controllerPath = projectPath + "/soj-backend/src/main/java/com/sjdddd/sojbackend/controller";
        }
        
        log.info("项目路径: {}", projectPath);
        log.info("控制器路径: {}", controllerPath);
        
        try {
            Map<String, List<AuthCheckInfo>> authCheckUsages = new HashMap<>();
            
            // 检查路径是否存在
            Path controllerDir = Paths.get(controllerPath);
            if (!Files.exists(controllerDir)) {
                log.error("控制器目录不存在: {}", controllerPath);
                return;
            }
            
            Files.walk(controllerDir)
                    .filter(path -> path.toString().endsWith(".java"))
                    .forEach(path -> {
                        try {
                            List<AuthCheckInfo> usages = scanFileForAuthCheck(path);
                            if (!usages.isEmpty()) {
                                authCheckUsages.put(path.getFileName().toString(), usages);
                            }
                        } catch (IOException e) {
                            log.error("扫描文件失败: {}", path, e);
                        }
                    });
            
            generateMigrationReport(authCheckUsages);
            generatePermissionConfigSQL(authCheckUsages);
            generateMigrationScript(authCheckUsages);
            
        } catch (IOException e) {
            log.error("扫描控制器目录失败", e);
        }
    }

    /**
     * 扫描单个Java文件中的@AuthCheck使用情况
     */
    private List<AuthCheckInfo> scanFileForAuthCheck(Path filePath) throws IOException {
        List<AuthCheckInfo> results = new ArrayList<>();
        List<String> lines = Files.readAllLines(filePath);
        
        Pattern authCheckPattern = Pattern.compile("@AuthCheck\\s*\\(\\s*mustRole\\s*=\\s*[\"']([^\"']+)[\"']\\s*\\)");
        Pattern methodPattern = Pattern.compile("public\\s+BaseResponse<[^>]+>\\s+(\\w+)\\s*\\(");
        Pattern permissionCheckPattern = Pattern.compile("@PermissionCheck\\s*\\(\\s*permissions\\s*=\\s*[\"']([^\"']+)[\"']\\s*\\)");
        
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            
            Matcher authCheckMatcher = authCheckPattern.matcher(line);
            if (authCheckMatcher.find()) {
                String role = authCheckMatcher.group(1);
                
                // 查找对应的方法名
                String methodName = null;
                String permissionCode = null;
                
                // 向下查找方法名和可能的@PermissionCheck
                for (int j = i + 1; j < Math.min(i + 5, lines.size()); j++) {
                    String nextLine = lines.get(j).trim();
                    
                    // 查找@PermissionCheck
                    Matcher permissionMatcher = permissionCheckPattern.matcher(nextLine);
                    if (permissionMatcher.find()) {
                        permissionCode = permissionMatcher.group(1);
                    }
                    
                    // 查找方法名
                    Matcher methodMatcher = methodPattern.matcher(nextLine);
                    if (methodMatcher.find()) {
                        methodName = methodMatcher.group(1);
                        break;
                    }
                }
                
                if (methodName != null) {
                    results.add(new AuthCheckInfo(
                        filePath.getFileName().toString(),
                        methodName,
                        role,
                        permissionCode,
                        i + 1
                    ));
                }
            }
        }
        
        return results;
    }

    /**
     * 生成迁移报告
     */
    private void generateMigrationReport(Map<String, List<AuthCheckInfo>> authCheckUsages) {
        log.info("=== 权限迁移分析报告 ===");
        log.info("共发现 {} 个文件使用了@AuthCheck注解", authCheckUsages.size());
        
        int totalMethods = 0;
        int withPermissionCheck = 0;
        int withoutPermissionCheck = 0;
        
        for (Map.Entry<String, List<AuthCheckInfo>> entry : authCheckUsages.entrySet()) {
            String fileName = entry.getKey();
            List<AuthCheckInfo> usages = entry.getValue();
            
            log.info("\n文件: {}", fileName);
            
            for (AuthCheckInfo info : usages) {
                totalMethods++;
                log.info("  方法: {} (第{}行)", info.methodName, info.lineNumber);
                log.info("    当前角色要求: {}", info.requiredRole);
                
                if (info.permissionCode != null) {
                    log.info("    已有权限代码: {}", info.permissionCode);
                    withPermissionCheck++;
                } else {
                    log.info("    缺少@PermissionCheck注解");
                    withoutPermissionCheck++;
                }
            }
        }
        
        log.info("\n=== 统计信息 ===");
        log.info("总方法数: {}", totalMethods);
        log.info("已有@PermissionCheck注解: {}", withPermissionCheck);
        log.info("缺少@PermissionCheck注解: {}", withoutPermissionCheck);
    }

    /**
     * 生成权限配置SQL脚本
     */
    private void generatePermissionConfigSQL(Map<String, List<AuthCheckInfo>> authCheckUsages) {
        StringBuilder sql = new StringBuilder();
        sql.append("-- 权限迁移：为硬编码的@AuthCheck创建动态权限配置\n");
        sql.append("-- 生成时间: ").append(new Date()).append("\n\n");
        
        Set<String> modulePermissions = new HashSet<>();
        Set<String> actionPermissions = new HashSet<>();
        
        // 收集所有需要的权限
        for (List<AuthCheckInfo> usages : authCheckUsages.values()) {
            for (AuthCheckInfo info : usages) {
                if (info.permissionCode != null) {
                    String[] parts = info.permissionCode.split(":");
                    if (parts.length == 2) {
                        modulePermissions.add(parts[0]);
                        actionPermissions.add(parts[1]);
                    }
                } else {
                    // 为没有权限代码的方法生成建议的权限代码
                    String suggestedModule = inferModuleFromController(info.fileName);
                    String suggestedAction = inferActionFromMethod(info.methodName);
                    modulePermissions.add(suggestedModule);
                    actionPermissions.add(suggestedAction);
                }
            }
        }
        
        // 生成模块权限插入语句
        sql.append("-- 1. 插入权限模块\n");
        for (String module : modulePermissions) {
            sql.append(String.format(
                "INSERT INTO permission_module (module_name, module_code, parent_id, module_level, sort_order, create_time, update_time) " +
                "VALUES ('%s', '%s', 0, 1, 1, NOW(), NOW()) " +
                "ON DUPLICATE KEY UPDATE update_time = NOW();\n",
                getModuleName(module), module
            ));
        }
        
        sql.append("\n-- 2. 插入权限操作\n");
        for (String action : actionPermissions) {
            sql.append(String.format(
                "INSERT INTO permission_action (action_name, action_code, module_id, sort_order, create_time, update_time) " +
                "VALUES ('%s', '%s', (SELECT id FROM permission_module WHERE module_code = '%s'), 1, NOW(), NOW()) " +
                "ON DUPLICATE KEY UPDATE update_time = NOW();\n",
                getActionName(action), action, getDefaultModuleForAction(action)
            ));
        }
        
        sql.append("\n-- 3. 为admin角色分配所有权限\n");
        sql.append("INSERT INTO role_permission (role_id, action_id, create_time, update_time)\n");
        sql.append("SELECT \n");
        sql.append("    (SELECT id FROM role WHERE role_code = 'admin'),\n");
        sql.append("    pa.id,\n");
        sql.append("    NOW(),\n");
        sql.append("    NOW()\n");
        sql.append("FROM permission_action pa\n");
        sql.append("WHERE NOT EXISTS (\n");
        sql.append("    SELECT 1 FROM role_permission rp \n");
        sql.append("    WHERE rp.role_id = (SELECT id FROM role WHERE role_code = 'admin') \n");
        sql.append("    AND rp.action_id = pa.id\n");
        sql.append(");\n");
        
        try {
            String scriptPath = System.getProperty("user.dir") + "/sql/permission_migration_config.sql";
            
            // 如果在soj-backend目录下启动，需要调整路径
            if (System.getProperty("user.dir").endsWith("soj-backend")) {
                scriptPath = System.getProperty("user.dir") + "/../sql/permission_migration_config.sql";
            }
            
            Files.write(Paths.get(scriptPath), sql.toString().getBytes());
            log.info("权限配置SQL脚本已生成: {}", scriptPath);
        } catch (IOException e) {
            log.error("生成权限配置SQL脚本失败", e);
        }
    }

    /**
     * 生成代码迁移脚本
     */
    private void generateMigrationScript(Map<String, List<AuthCheckInfo>> authCheckUsages) {
        StringBuilder script = new StringBuilder();
        script.append("#!/bin/bash\n");
        script.append("# 权限注解迁移脚本\n");
        script.append("# 将@AuthCheck替换为@PermissionCheck\n\n");
        
        for (Map.Entry<String, List<AuthCheckInfo>> entry : authCheckUsages.entrySet()) {
            String fileName = entry.getKey();
            List<AuthCheckInfo> usages = entry.getValue();
            
            script.append(String.format("echo \"处理文件: %s\"\n", fileName));
            
            for (AuthCheckInfo info : usages) {
                if (info.permissionCode == null) {
                    // 生成建议的权限代码
                    String suggestedModule = inferModuleFromController(info.fileName);
                    String suggestedAction = inferActionFromMethod(info.methodName);
                    String suggestedPermission = suggestedModule + ":" + suggestedAction;
                    
                    script.append(String.format(
                        "# 方法: %s, 建议权限: %s\n",
                        info.methodName, suggestedPermission
                    ));
                    
                    script.append(String.format(
                        "sed -i 's/@AuthCheck(mustRole = \"%s\")/@PermissionCheck(permissions = \"%s\")/g' src/main/java/com/sjdddd/sojbackend/controller/%s\n",
                        info.requiredRole, suggestedPermission, fileName
                    ));
                } else {
                    // 直接移除@AuthCheck，保留@PermissionCheck
                    script.append(String.format(
                        "# 方法: %s, 已有权限: %s, 移除@AuthCheck\n",
                        info.methodName, info.permissionCode
                    ));
                    
                    script.append(String.format(
                        "sed -i '/@AuthCheck(mustRole = \"%s\")/d' src/main/java/com/sjdddd/sojbackend/controller/%s\n",
                        info.requiredRole, fileName
                    ));
                }
            }
            
            script.append("\n");
        }
        
        try {
            String scriptPath = System.getProperty("user.dir") + "/migration_script.sh";
            
            // 如果在soj-backend目录下启动，需要调整路径
            if (System.getProperty("user.dir").endsWith("soj-backend")) {
                scriptPath = System.getProperty("user.dir") + "/../migration_script.sh";
            }
            
            Files.write(Paths.get(scriptPath), script.toString().getBytes());
            // 设置执行权限
            new File(scriptPath).setExecutable(true);
            log.info("代码迁移脚本已生成: {}", scriptPath);
        } catch (IOException e) {
            log.error("生成代码迁移脚本失败", e);
        }
    }

    /**
     * 从控制器文件名推断模块名
     */
    private String inferModuleFromController(String fileName) {
        String name = fileName.replace("Controller.java", "").toLowerCase();
        if (name.contains("user")) return "user_manage";
        if (name.contains("question")) return "question_manage";
        if (name.contains("post")) return "post_manage";
        if (name.contains("contest")) return "contest_manage";
        if (name.contains("permission")) return "permission_manage";
        if (name.contains("message")) return "message_manage";
        if (name.contains("announcement")) return "announcement_manage";
        return name + "_manage";
    }

    /**
     * 从方法名推断操作类型
     */
    private String inferActionFromMethod(String methodName) {
        String lower = methodName.toLowerCase();
        if (lower.contains("create") || lower.contains("add")) return "create";
        if (lower.contains("update") || lower.contains("edit") || lower.contains("modify")) return "edit";
        if (lower.contains("delete") || lower.contains("remove")) return "delete";
        if (lower.contains("list") || lower.contains("get") || lower.contains("query")) return "view";
        if (lower.contains("export")) return "export";
        if (lower.contains("import")) return "import";
        return "manage";
    }

    /**
     * 获取模块中文名称
     */
    private String getModuleName(String moduleCode) {
        switch (moduleCode) {
            case "user_manage": return "用户管理";
            case "question_manage": return "题目管理";
            case "post_manage": return "帖子管理";
            case "contest_manage": return "比赛管理";
            case "permission_manage": return "权限管理";
            case "message_manage": return "消息管理";
            case "announcement_manage": return "公告管理";
            default: return moduleCode.replace("_", " ");
        }
    }

    /**
     * 获取操作中文名称
     */
    private String getActionName(String actionCode) {
        switch (actionCode) {
            case "create": return "创建";
            case "edit": return "编辑";
            case "delete": return "删除";
            case "view": return "查看";
            case "export": return "导出";
            case "import": return "导入";
            case "manage": return "管理";
            default: return actionCode;
        }
    }

    /**
     * 获取操作的默认模块
     */
    private String getDefaultModuleForAction(String actionCode) {
        // 这里可以根据实际情况调整
        return "system_manage";
    }

    /**
     * 权限检查信息
     */
    private static class AuthCheckInfo {
        String fileName;
        String methodName;
        String requiredRole;
        String permissionCode;
        int lineNumber;

        public AuthCheckInfo(String fileName, String methodName, String requiredRole, String permissionCode, int lineNumber) {
            this.fileName = fileName;
            this.methodName = methodName;
            this.requiredRole = requiredRole;
            this.permissionCode = permissionCode;
            this.lineNumber = lineNumber;
        }
    }
}