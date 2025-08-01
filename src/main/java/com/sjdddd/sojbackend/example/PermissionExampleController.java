package com.sjdddd.sojbackend.example;

import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.annotation.ResourcePermission;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ResultUtils;
import org.springframework.web.bind.annotation.*;

/**
 * 权限注解使用示例
 *
 * 演示如何使用新的权限检查注解系统
 *
 * @author sjdddd
 */
@RestController
@RequestMapping("/api/permission/example")
public class PermissionExampleController {

    /**
     * 示例1: 使用@PermissionCheck进行模块权限检查
     * 需要具有question_manage:create权限
     */
    @PostMapping("/create-question")
    @PermissionCheck(permissions = {"question_manage:create"}, message = "没有题目创建权限")
    public BaseResponse<String> createQuestion(@RequestBody String questionData) {
        // 业务逻辑：创建题目
        return ResultUtils.success("题目创建成功");
    }

    /**
     * 示例2: 使用@PermissionCheck进行多权限检查（AND逻辑）
     * 需要同时具有contest_manage:create和question_manage:view权限
     */
    @PostMapping("/create-contest")
    @PermissionCheck(
        permissions = {"contest_manage:create", "question_manage:view"},
        logic = PermissionCheck.LogicType.AND,
        message = "没有足够的竞赛管理权限"
    )
    public BaseResponse<String> createContest(@RequestBody String contestData) {
        // 业务逻辑：创建竞赛
        return ResultUtils.success("竞赛创建成功");
    }

    /**
     * 示例3: 使用@PermissionCheck进行多权限检查（OR逻辑）
     * 具有admin角色或super_admin角色之一即可
     */
    @GetMapping("/admin-panel")
    @PermissionCheck(
        permissions = {"admin_panel:view"},
        logic = PermissionCheck.LogicType.OR,
        mustRole = "admin",
        message = "需要管理员权限"
    )
    public BaseResponse<String> adminPanel() {
        // 业务逻辑：管理员面板
        return ResultUtils.success("管理员面板数据");
    }

    /**
     * 示例4: 使用@ResourcePermission进行资源级权限检查
     * 检查用户对特定题目的编辑权限
     */
    @PutMapping("/edit-question/{questionId}")
    @ResourcePermission(
        resourceType = "question",
        resourceIdParam = "questionId",
        action = "edit",
        allowOwner = true,
        message = "没有编辑该题目的权限"
    )
    public BaseResponse<String> editQuestion(@PathVariable Long questionId, @RequestBody String questionData) {
        // 业务逻辑：编辑题目
        return ResultUtils.success("题目编辑成功");
    }

    /**
     * 示例5: 使用@ResourcePermission从请求对象中获取资源ID
     * 支持嵌套属性提取
     */
    @PostMapping("/update-contest")
    @ResourcePermission(
        resourceType = "contest",
        resourceIdParam = "request.contestId",
        action = "update",
        allowOwner = true,
        ownerIdParam = "request.userId",
        message = "没有更新该竞赛的权限"
    )
    public BaseResponse<String> updateContest(@RequestBody ContestUpdateRequest request) {
        // 业务逻辑：更新竞赛
        return ResultUtils.success("竞赛更新成功");
    }

    /**
     * 示例6: 组合使用两种注解
     * 既要检查模块权限，又要检查资源权限
     */
    @DeleteMapping("/delete-question/{questionId}")
    @PermissionCheck(permissions = {"question_manage:delete"}, message = "没有题目删除权限")
    @ResourcePermission(
        resourceType = "question",
        resourceIdParam = "questionId",
        action = "delete",
        allowOwner = false, // 删除操作不允许仅凭所有者身份执行
        message = "没有删除该题目的权限"
    )
    public BaseResponse<String> deleteQuestion(@PathVariable Long questionId) {
        // 业务逻辑：删除题目
        return ResultUtils.success("题目删除成功");
    }

    /**
     * 内部类：用于演示嵌套属性提取
     */
    public static class ContestUpdateRequest {
        private Long contestId;
        private Long userId;
        private String contestData;

        // Getters and setters
        public Long getContestId() { return contestId; }
        public void setContestId(Long contestId) { this.contestId = contestId; }

        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }

        public String getContestData() { return contestData; }
        public void setContestData(String contestData) { this.contestData = contestData; }
    }
}
