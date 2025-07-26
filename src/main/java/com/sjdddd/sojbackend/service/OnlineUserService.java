package com.sjdddd.sojbackend.service;

/**
 * 在线用户状态管理服务
 */
public interface OnlineUserService {
    
    /**
     * 更新用户在线状态
     */
    void updateOnlineStatus(Long userId, boolean online);
    
    /**
     * 检查用户是否在线
     */
    boolean isUserOnline(Long userId);
    
    /**
     * 获取在线用户数量
     */
    long getOnlineUserCount();
}