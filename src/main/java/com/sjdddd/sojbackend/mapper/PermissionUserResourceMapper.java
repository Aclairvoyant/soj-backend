package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.PermissionUserResource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 用户资源权限 Mapper
 */
@Mapper
public interface PermissionUserResourceMapper extends BaseMapper<PermissionUserResource> {
    
    /**
     * 根据用户ID和资源信息查询权限
     */
    PermissionUserResource selectByUserAndResource(@Param("userId") Long userId, 
                                                   @Param("resourceType") String resourceType,
                                                   @Param("resourceId") Long resourceId,
                                                   @Param("actionCode") String actionCode);
    
    /**
     * 根据用户ID获取所有资源权限
     */
    List<PermissionUserResource> selectByUserId(@Param("userId") Long userId);
    
    /**
     * 根据资源信息获取所有用户权限
     */
    List<PermissionUserResource> selectByResource(@Param("resourceType") String resourceType,
                                                  @Param("resourceId") Long resourceId);
    
    /**
     * 检查用户是否有指定资源权限
     */
    int checkUserResourcePermission(@Param("userId") Long userId,
                                    @Param("resourceType") String resourceType,
                                    @Param("resourceId") Long resourceId,
                                    @Param("actionCode") String actionCode);
    
    /**
     * 获取有效的用户资源权限（未过期）
     */
    List<PermissionUserResource> selectValidPermissions(@Param("userId") Long userId,
                                                        @Param("currentTime") Date currentTime);
    
    /**
     * 批量删除用户资源权限
     */
    int deleteBatchByUserId(@Param("userId") Long userId);
    
    /**
     * 清理过期的权限
     */
    int deleteExpiredPermissions(@Param("currentTime") Date currentTime);

    /**
     * 获取用户所有有效的资源权限（未删除且未过期）
     */
    List<PermissionUserResource> selectActiveByUserId(@Param("userId") Long userId);
}