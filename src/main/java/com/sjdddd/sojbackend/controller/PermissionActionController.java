package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.PermissionActionMapper;
import com.sjdddd.sojbackend.mapper.PermissionModuleMapper;
import com.sjdddd.sojbackend.mapper.PermissionRoleActionMapper;
import com.sjdddd.sojbackend.model.entity.PermissionAction;
import com.sjdddd.sojbackend.model.entity.PermissionModule;
import com.sjdddd.sojbackend.model.entity.PermissionRoleAction;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/permission/action")
@RequiredArgsConstructor
public class PermissionActionController {
    private final PermissionActionMapper actions;
    private final PermissionModuleMapper modules;
    private final PermissionRoleActionMapper grants;

    public record ActionForm(String moduleCode, String actionCode, String actionName, String description) {}

    private void validate(ActionForm form) {
        if (form == null || form.moduleCode() == null || form.moduleCode().isBlank()
            || form.actionCode() == null || !form.actionCode().matches("[a-zA-Z0-9_:-]{1,100}")
            || form.actionName() == null || form.actionName().isBlank() || form.actionName().length() > 100
            || (form.description() != null && form.description().length() > 255)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请检查模块、操作代码、名称和描述");
        }
    }

    @PostMapping
    @AuthCheck(mustRole = "admin")
    @Transactional
    public BaseResponse<Long> create(@RequestBody ActionForm form) {
        validate(form);
        PermissionModule module = modules.selectOne(new QueryWrapper<PermissionModule>().eq("moduleCode", form.moduleCode()).last("FOR UPDATE"));
        if (module == null) throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "模块不存在");
        if (actions.selectCount(new QueryWrapper<PermissionAction>().eq("moduleId",module.getId()).eq("actionCode", form.actionCode())) > 0)
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "模块内操作代码已存在");
        PermissionAction action = new PermissionAction();
        action.setModuleId(module.getId());
        action.setActionCode(form.actionCode());
        action.setActionName(form.actionName().trim());
        action.setDescription(form.description());
        if (actions.insert(action) != 1) throw new BusinessException(ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(action.getId());
    }

    @PutMapping("/{id}")
    @AuthCheck(mustRole = "admin")
    @Transactional
    public BaseResponse<Boolean> edit(@PathVariable Long id, @RequestBody ActionForm form) {
        validate(form);
        PermissionAction action = requireAction(id);
        PermissionModule module = modules.selectById(action.getModuleId());
        if (module == null || !module.getModuleCode().equals(form.moduleCode()) || !action.getActionCode().equals(form.actionCode()))
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "已有操作不能更换模块或操作代码");
        action.setActionName(form.actionName().trim());
        action.setDescription(form.description() == null ? "" : form.description());
        if (actions.updateById(action) != 1) throw new BusinessException(ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    @DeleteMapping("/{id}")
    @AuthCheck(mustRole = "admin")
    @Transactional
    public BaseResponse<Boolean> delete(@PathVariable Long id) {
        requireAction(id);
        if (grants.selectCount(new QueryWrapper<PermissionRoleAction>().eq("actionId",id)) > 0)
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "有角色仍在使用此操作，请先解除角色关联");
        if (actions.deleteById(id) != 1) throw new BusinessException(ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    private PermissionAction requireAction(Long id) {
        PermissionAction action = actions.selectOne(new QueryWrapper<PermissionAction>().eq("id",id).last("FOR UPDATE"));
        if (action == null) throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "权限操作不存在");
        return action;
    }
}
