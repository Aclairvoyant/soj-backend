package com.sjdddd.sojbackend.service.impl;

import com.sjdddd.sojbackend.service.OnlineUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

/**
 * 在线用户状态管理服务实现
 */
@Service
@Slf4j
public class OnlineUserServiceImpl implements OnlineUserService {
    
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    
    private static final String ONLINE_USERS_KEY = "push:online:users";
    
    @Override
    public void updateOnlineStatus(Long userId, boolean online) {
        try {
            log.info("开始更新用户在线状态: userId={}, online={}", userId, online);
            if (online) {
                redisTemplate.opsForSet().add(ONLINE_USERS_KEY, userId.toString());
            } else {
                redisTemplate.opsForSet().remove(ONLINE_USERS_KEY, userId.toString());
            }
            log.info("用户在线状态更新成功: userId={}, online={}", userId, online);
        } catch (Exception e) {
            log.error("更新在线用户状态失败: userId={}, online={}", userId, online, e);
        }
    }
    
    @Override
    public boolean isUserOnline(Long userId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.opsForSet().isMember(ONLINE_USERS_KEY, userId.toString()));
        } catch (Exception e) {
            log.error("检查用户在线状态失败: userId={}", userId, e);
            return false;
        }
    }
    
    @Override
    public long getOnlineUserCount() {
        try {
            Long size = redisTemplate.opsForSet().size(ONLINE_USERS_KEY);
            return size != null ? size : 0;
        } catch (Exception e) {
            log.error("获取在线用户数量失败", e);
            return 0;
        }
    }
}