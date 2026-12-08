package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.mapper.DistributedBalanceConfigMapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedBalanceConfig;
import com.sjdddd.sojbackend.distributed.service.DistributedBalanceConfigService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 分布式负载均衡配置服务实现
 * @author sjdddd
 */
@Service
@Slf4j
public class DistributedBalanceConfigServiceImpl extends ServiceImpl<DistributedBalanceConfigMapper, DistributedBalanceConfig>
        implements DistributedBalanceConfigService {

    @Resource private org.springframework.context.ApplicationEventPublisher events;
    private void changed() { events.publishEvent(new com.sjdddd.sojbackend.distributed.service.DistributedConfigChanged()); }

    @Resource
    private DistributedBalanceConfigMapper configMapper;
    @Resource private com.sjdddd.sojbackend.mapper.TaskQueueConfigMapper queueMapper;
    private void syncQueue(String key, String value) {
        String field = switch(key) {
            case "task_queue_max_concurrency" -> "maxConcurrency";
            case "task_queue_timeout" -> "taskTimeout";
            case "task_queue_max_retry" -> "maxRetryCount";
            default -> null;
        };
        if (field != null) queueMapper.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<com.sjdddd.sojbackend.distributed.model.entity.TaskQueueConfig>()
                .eq("isEnabled",1).set(field, Integer.parseInt(value)));
    }
    private void validate(String key, String value) {
        if ("task_queue_status".equals(key) && !("RUNNING".equals(value) || "PAUSED".equals(value)))
            throw new com.sjdddd.sojbackend.exception.BusinessException(com.sjdddd.sojbackend.common.ErrorCode.PARAMS_ERROR,"队列状态无效");
        int min=0,max=0;
        switch(key) {
            case "task_queue_max_concurrency" -> {min=1;max=100;}
            case "task_queue_timeout" -> {min=10;max=3600;}
            case "task_queue_max_retry" -> {min=0;max=10;}
        }
        if (max>0) {
            try {int number=Integer.parseInt(value);if(number<min || number>max)throw new NumberFormatException();}
            catch(NumberFormatException e) {throw new com.sjdddd.sojbackend.exception.BusinessException(com.sjdddd.sojbackend.common.ErrorCode.PARAMS_ERROR,"队列配置超出有效范围");}
        }
    }


    @Override
    @Transactional(rollbackFor=Exception.class)
    @org.springframework.cache.annotation.CacheEvict(value="configCache",allEntries=true)
    public boolean updateConfigById(Long id, String key, String value, String type, String description) {
        var existing=this.getById(id);
        if(existing==null) throw new com.sjdddd.sojbackend.exception.BusinessException(com.sjdddd.sojbackend.common.ErrorCode.NOT_FOUND_ERROR);
        if(!existing.getConfigKey().equals(key)) throw new com.sjdddd.sojbackend.exception.BusinessException(com.sjdddd.sojbackend.common.ErrorCode.PARAMS_ERROR,"配置键不可修改");
        return saveOrUpdateConfig(key,value,type,description);
    }

    @Override
    public Page<DistributedBalanceConfig> getConfigPage(long current, long size, String configType, String configKey) {
        QueryWrapper<DistributedBalanceConfig> queryWrapper = new QueryWrapper<>();

        // 配置类型过滤
        if (StringUtils.isNotBlank(configType)) {
            queryWrapper.eq("configType", configType);
        }

        // 配置键模糊查询
        if (StringUtils.isNotBlank(configKey)) {
            queryWrapper.like("configKey", configKey);
        }

        // 排序
        queryWrapper.orderByAsc("configType", "configKey");

        return this.page(new Page<>(current, size), queryWrapper);
    }

    @Override
    public String getConfigValue(String configKey) {
        if (StringUtils.isBlank(configKey)) {
            return null;
        }

        DistributedBalanceConfig config = configMapper.getByConfigKey(configKey);
        return config != null ? config.getConfigValue() : null;
    }

    @Override
    public String getConfigValue(String configKey, String defaultValue) {
        String value = getConfigValue(configKey);
        return StringUtils.isNotBlank(value) ? value : defaultValue;
    }

    @Override
    public List<DistributedBalanceConfig> getConfigsByType(String configType) {
        if (StringUtils.isBlank(configType)) {
            return null;
        }

        return configMapper.getByConfigType(configType);
    }

    @Override
    public Map<String, String> getConfigMapByType(String configType) {
        List<DistributedBalanceConfig> configs = getConfigsByType(configType);
        if (configs == null || configs.isEmpty()) {
            return new HashMap<>();
        }

        return configs.stream()
                .collect(Collectors.toMap(
                        DistributedBalanceConfig::getConfigKey,
                        DistributedBalanceConfig::getConfigValue,
                        (existing, replacement) -> existing
                ));
    }

    @Override
    public List<String> getAllConfigTypes() {
        return configMapper.getAllConfigTypes();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @org.springframework.cache.annotation.CacheEvict(value="configCache",allEntries=true)
    public boolean saveOrUpdateConfig(String configKey, String configValue, String configType, String description) {
        if (StringUtils.isAnyBlank(configKey, configValue, configType)) {
            log.error("配置参数不能为空：configKey={}, configValue={}, configType={}", configKey, configValue, configType);
            return false;
        }

        validate(configKey,configValue);
        try {
            syncQueue(configKey,configValue);
            configMapper.restoreDeleted(configKey);
            // 查询是否已存在
            DistributedBalanceConfig existingConfig = configMapper.getByConfigKey(configKey);

            if (existingConfig != null) {
                // 更新现有配置
                existingConfig.setConfigValue(configValue);
                existingConfig.setConfigType(configType);
                existingConfig.setDescription(description);
                boolean updated=this.updateById(existingConfig);if (!updated) throw new IllegalStateException("配置更新失败");changed();return true;
            } else {
                // 创建新配置
                DistributedBalanceConfig newConfig = new DistributedBalanceConfig();
                newConfig.setConfigKey(configKey);
                newConfig.setConfigValue(configValue);
                newConfig.setConfigType(configType);
                newConfig.setDescription(description);
                boolean saved=this.save(newConfig);if (!saved) throw new IllegalStateException("配置写入失败");changed();return true;
            }
        } catch (Exception e) {
            log.error("保存或更新配置失败：configKey={}", configKey, e);
            throw new IllegalStateException("分布式配置变更失败",e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @org.springframework.cache.annotation.CacheEvict(value="configCache",allEntries=true)
    public boolean batchSaveOrUpdateConfigs(List<DistributedBalanceConfig> configs) {
        if (configs == null || configs.isEmpty()) {
            return true;
        }

        try {
            for (DistributedBalanceConfig config : configs) {
                if (!saveOrUpdateConfig(config.getConfigKey(), config.getConfigValue(),
                        config.getConfigType(), config.getDescription())) {
                    log.error("批量保存配置失败：configKey={}", config.getConfigKey());
                    throw new IllegalStateException("批量保存配置失败");
                }
            }
            return true;
        } catch (Exception e) {
            log.error("批量保存配置异常", e);
            throw new IllegalStateException("分布式配置变更失败",e);
        }
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value="configCache",allEntries=true)
    public boolean deleteConfig(Long id) {
        if (id == null || id <= 0) {
            return false;
        }

        try {
            boolean result=this.removeById(id);changed();return result;
        } catch (Exception e) {
            log.error("删除配置失败：id={}", id, e);
            throw new IllegalStateException("分布式配置变更失败",e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @org.springframework.cache.annotation.CacheEvict(value="configCache",allEntries=true)
    public boolean batchDeleteConfigs(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }

        try {
            boolean result=this.removeByIds(ids);changed();return result;
        } catch (Exception e) {
            log.error("批量删除配置失败：ids={}", ids, e);
            throw new IllegalStateException("分布式配置变更失败",e);
        }
    }

    @Override
    @org.springframework.cache.annotation.CacheEvict(value="configCache",allEntries=true)
    public boolean deleteConfigByKey(String configKey) {
        if (StringUtils.isBlank(configKey)) {
            return false;
        }

        try {
            QueryWrapper<DistributedBalanceConfig> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("configKey", configKey);
            boolean result=this.remove(queryWrapper);changed();return result;
        } catch (Exception e) {
            log.error("根据配置键删除配置失败：configKey={}", configKey, e);
            throw new IllegalStateException("分布式配置变更失败",e);
        }
    }
}
