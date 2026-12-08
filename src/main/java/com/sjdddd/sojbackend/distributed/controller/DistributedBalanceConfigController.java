package com.sjdddd.sojbackend.distributed.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.DeleteRequest;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedBalanceConfig;
import com.sjdddd.sojbackend.distributed.service.DistributedBalanceConfigService;
import com.sjdddd.sojbackend.exception.BusinessException;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 分布式负载均衡配置管理接口
 * @author sjdddd
 */
@Tag(name = "分布式负载均衡配置管理")
@RestController
@RequestMapping("/distributed/balance/config")
@Slf4j
public class DistributedBalanceConfigController {

    @Resource
    private DistributedBalanceConfigService configService;

    @Operation(summary = "分页查询配置")
    @GetMapping("/page")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Page<DistributedBalanceConfig>> getConfigPage(
            @Parameter(description = "当前页") @RequestParam(defaultValue = "1") long current,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") long size,
            @Parameter(description = "配置类型") @RequestParam(required = false) String configType,
            @Parameter(description = "配置键") @RequestParam(required = false) String configKey) {
        
        Page<DistributedBalanceConfig> configPage = configService.getConfigPage(current, size, configType, configKey);
        return ResultUtils.success(configPage);
    }

    @Operation(summary = "根据ID查询配置")
    @GetMapping("/{id}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<DistributedBalanceConfig> getConfigById(@PathVariable Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置ID不能为空");
        }
        
        DistributedBalanceConfig config = configService.getById(id);
        if (config == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "配置不存在");
        }
        
        return ResultUtils.success(config);
    }

    @Operation(summary = "根据配置键查询配置值")
    @GetMapping("/value/{configKey}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<String> getConfigValue(@PathVariable String configKey) {
        if (StringUtils.isBlank(configKey)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置键不能为空");
        }
        
        String configValue = configService.getConfigValue(configKey);
        return ResultUtils.success(configValue);
    }

    @Operation(summary = "根据配置类型查询配置列表")
    @GetMapping("/type/{configType}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<List<DistributedBalanceConfig>> getConfigsByType(@PathVariable String configType) {
        if (StringUtils.isBlank(configType)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置类型不能为空");
        }
        
        List<DistributedBalanceConfig> configs = configService.getConfigsByType(configType);
        return ResultUtils.success(configs);
    }

    @Operation(summary = "根据配置类型查询配置键值对映射")
    @GetMapping("/map/{configType}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)  
    public BaseResponse<Map<String, String>> getConfigMapByType(@PathVariable String configType) {
        if (StringUtils.isBlank(configType)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置类型不能为空");
        }
        
        Map<String, String> configMap = configService.getConfigMapByType(configType);
        return ResultUtils.success(configMap);
    }

    @Operation(summary = "获取所有配置类型")
    @GetMapping("/types")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<List<String>> getAllConfigTypes() {
        List<String> configTypes = configService.getAllConfigTypes();
        return ResultUtils.success(configTypes);
    }

    @Operation(summary = "新增配置")
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Boolean> addConfig(@RequestBody DistributedBalanceConfig config) {
        if (config == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数不能为空");
        }
        
        if (StringUtils.isAnyBlank(config.getConfigKey(), config.getConfigValue(), config.getConfigType())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置键、配置值、配置类型不能为空");
        }
        
        boolean result = configService.saveOrUpdateConfig(
                config.getConfigKey(),
                config.getConfigValue(),
                config.getConfigType(),
                config.getDescription()
        );
        
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "新增配置失败");
        }
        
        return ResultUtils.success(true);
    }

    @Operation(summary = "更新配置")
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Boolean> updateConfig(@RequestBody DistributedBalanceConfig config) {
        if (config == null || config.getId() == null || config.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置ID不能为空");
        }
        
        if (StringUtils.isAnyBlank(config.getConfigKey(), config.getConfigValue(), config.getConfigType())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置键、配置值、配置类型不能为空");
        }
        
        boolean result = configService.updateConfigById(config.getId(),config.getConfigKey(),config.getConfigValue(),config.getConfigType(),config.getDescription());
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "更新配置失败");
        }
        
        return ResultUtils.success(true);
    }

    @Operation(summary = "批量新增或更新配置")
    @PostMapping("/batch")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Boolean> batchSaveOrUpdateConfigs(@RequestBody List<DistributedBalanceConfig> configs) {
        if (configs == null || configs.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置列表不能为空");
        }
        
        // 验证每个配置的必要字段
        for (DistributedBalanceConfig config : configs) {
            if (StringUtils.isAnyBlank(config.getConfigKey(), config.getConfigValue(), config.getConfigType())) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, 
                        "配置键、配置值、配置类型不能为空：" + config.getConfigKey());
            }
        }
        
        boolean result = configService.batchSaveOrUpdateConfigs(configs);
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "批量保存配置失败");
        }
        
        return ResultUtils.success(true);
    }

    @Operation(summary = "删除配置")
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Boolean> deleteConfig(@RequestBody DeleteRequest deleteRequest) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置ID不能为空");
        }
        
        boolean result = configService.deleteConfig(deleteRequest.getId());
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "删除配置失败");
        }
        
        return ResultUtils.success(true);
    }

    @Operation(summary = "批量删除配置")
    @PostMapping("/delete/batch")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Boolean> batchDeleteConfigs(@RequestBody List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置ID列表不能为空");
        }
        
        boolean result = configService.batchDeleteConfigs(ids);
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "批量删除配置失败");
        }
        
        return ResultUtils.success(true);
    }

    @Operation(summary = "根据配置键删除配置")
    @DeleteMapping("/key/{configKey}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Boolean> deleteConfigByKey(@PathVariable String configKey) {
        if (StringUtils.isBlank(configKey)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置键不能为空");
        }
        
        boolean result = configService.deleteConfigByKey(configKey);
        if (!result) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "删除配置失败");
        }
        
        return ResultUtils.success(true);
    }
}