package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.utils.PermissionMigrationHelper;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 权限迁移控制器
 * 提供从硬编码@AuthCheck到动态@PermissionCheck的迁移功能
 *
 * @author sjdddd
 */
@Api(tags = "权限迁移接口")
@RestController
@RequestMapping("/migration")
@Slf4j
public class PermissionMigrationController {

    @Resource
    private PermissionMigrationHelper permissionMigrationHelper;

    @ApiOperation(value = "扫描@AuthCheck使用情况")
    @PostMapping("/scan")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> scanAuthCheckUsage() {
        try {
            log.info("开始扫描@AuthCheck使用情况...");
            permissionMigrationHelper.scanAuthCheckUsage();
            
            return ResultUtils.success("@AuthCheck使用情况扫描完成，请查看日志和生成的迁移文件");
        } catch (Exception e) {
            log.error("扫描@AuthCheck使用情况失败", e);
            return ResultUtils.error(500, "扫描失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "获取迁移指导")
    @GetMapping("/guide")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> getMigrationGuide() {
        StringBuilder guide = new StringBuilder();
        guide.append("权限系统迁移指导\n\n");
        guide.append("当前问题:\n");
        guide.append("- 后端使用硬编码的@AuthCheck(mustRole=\"admin\")注解\n");
        guide.append("- 前端权限配置无法动态修改后端权限\n");
        guide.append("- 存在@AuthCheck和@PermissionCheck双重注解冲突\n\n");
        
        guide.append("解决方案:\n");
        guide.append("1. 扫描分析: 调用 POST /migration/scan 扫描所有@AuthCheck使用情况\n");
        guide.append("2. 数据库配置: 执行生成的 sql/permission_migration_config.sql\n");
        guide.append("3. 代码迁移: 执行生成的 migration_script.sh\n");
        guide.append("4. 测试验证: 确认迁移后功能正常\n\n");
        
        guide.append("迁移后效果:\n");
        guide.append("- 移除硬编码的@AuthCheck注解\n");
        guide.append("- 使用动态的@PermissionCheck注解\n");
        guide.append("- 前端可通过权限管理界面动态配置权限\n");
        guide.append("- 权限配置存储在数据库中，支持实时更新\n");
        
        return ResultUtils.success(guide.toString());
    }
}