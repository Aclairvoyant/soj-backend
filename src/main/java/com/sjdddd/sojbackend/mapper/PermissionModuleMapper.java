package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.PermissionModule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 权限模块 Mapper
 */
@Mapper
public interface PermissionModuleMapper extends BaseMapper<PermissionModule> {
    
    /**
     * 根据模块代码获取模块信息
     */
    PermissionModule selectByModuleCode(@Param("moduleCode") String moduleCode);
    
    /**
     * 根据父模块ID获取子模块列表
     */
    List<PermissionModule> selectByParentId(@Param("parentId") Long parentId);
    
    /**
     * 获取所有启用的模块
     */
    List<PermissionModule> selectEnabledModules();
    
    /**
     * 根据模块层级获取模块列表
     */
    List<PermissionModule> selectByModuleLevel(@Param("moduleLevel") Integer moduleLevel);
    
    /**
     * 获取顶级模块列表
     */
    List<PermissionModule> selectTopLevelModules();
    
    /**
     * 根据排序获取模块列表
     */
    List<PermissionModule> selectOrderBySortOrder();
}