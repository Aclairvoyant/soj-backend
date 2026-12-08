package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedBalanceConfig;

import java.util.List;
import java.util.Map;

/**
 * 分布式负载均衡配置服务接口
 * @author sjdddd
 */
public interface DistributedBalanceConfigService extends IService<DistributedBalanceConfig> {

    /**
     * 分页查询配置
     * @param current 当前页
     * @param size 页大小
     * @param configType 配置类型（可选）
     * @param configKey 配置键（可选，支持模糊查询）
     * @return 分页结果
     */
    Page<DistributedBalanceConfig> getConfigPage(long current, long size, String configType, String configKey);

    /**
     * 根据配置键获取配置值
     * @param configKey 配置键
     * @return 配置值
     */
    String getConfigValue(String configKey);

    /**
     * 根据配置键获取配置值，如果不存在返回默认值
     * @param configKey 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    String getConfigValue(String configKey, String defaultValue);

    /**
     * 根据配置类型获取所有配置
     * @param configType 配置类型
     * @return 配置列表
     */
    List<DistributedBalanceConfig> getConfigsByType(String configType);

    /**
     * 根据配置类型获取配置键值对映射
     * @param configType 配置类型
     * @return 配置键值对映射
     */
    Map<String, String> getConfigMapByType(String configType);

    /**
     * 获取所有配置类型
     * @return 配置类型列表
     */
    List<String> getAllConfigTypes();

    /**
     * 创建或更新配置
     * @param configKey 配置键
     * @param configValue 配置值
     * @param configType 配置类型
     * @param description 配置描述
     * @return 是否成功
     */
    boolean saveOrUpdateConfig(String configKey, String configValue, String configType, String description);

    /**
     * 批量创建或更新配置
     * @param configs 配置列表
     * @return 是否成功
     */
    boolean batchSaveOrUpdateConfigs(List<DistributedBalanceConfig> configs);

    /**
     * 删除配置
     * @param id 配置ID
     * @return 是否成功
     */
    boolean deleteConfig(Long id);
    boolean updateConfigById(Long id,String key,String value,String type,String description);

    /**
     * 批量删除配置
     * @param ids 配置ID列表
     * @return 是否成功
     */
    boolean batchDeleteConfigs(List<Long> ids);

    /**
     * 根据配置键删除配置
     * @param configKey 配置键
     * @return 是否成功
     */
    boolean deleteConfigByKey(String configKey);
}