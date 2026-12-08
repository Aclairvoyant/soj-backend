package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedBalanceConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 分布式负载均衡配置表 Mapper
 * @author sjdddd
 */
@Mapper
public interface DistributedBalanceConfigMapper extends BaseMapper<DistributedBalanceConfig> {
    @org.apache.ibatis.annotations.Update("UPDATE distributed_balance_config SET isDelete=0 WHERE configKey=#{configKey} AND isDelete=1")
    int restoreDeleted(@Param("configKey") String configKey);


    /**
     * 根据配置键获取配置
     * @param configKey 配置键
     * @return 配置对象
     */
    @Select("SELECT * FROM distributed_balance_config WHERE configKey = #{configKey} AND isDelete = 0")
    DistributedBalanceConfig getByConfigKey(@Param("configKey") String configKey);

    /**
     * 根据配置类型获取配置列表
     * @param configType 配置类型
     * @return 配置列表
     */
    @Select("SELECT * FROM distributed_balance_config WHERE configType = #{configType} AND isDelete = 0 ORDER BY configKey")
    List<DistributedBalanceConfig> getByConfigType(@Param("configType") String configType);

    /**
     * 获取所有配置类型
     * @return 配置类型列表
     */
    @Select("SELECT DISTINCT configType FROM distributed_balance_config WHERE isDelete = 0 ORDER BY configType")
    List<String> getAllConfigTypes();
}
