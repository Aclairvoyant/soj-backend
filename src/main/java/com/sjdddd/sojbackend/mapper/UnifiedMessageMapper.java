package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 统一消息Mapper
 */
@Mapper
public interface UnifiedMessageMapper extends BaseMapper<UnifiedMessage> {
    
    /**
     * 获取用户各分类未读消息数量
     */
    @Select("SELECT category, COUNT(*) as count FROM unified_message " +
            "WHERE recipient_id = #{userId} AND status = 0 AND is_delete = 0 " +
            "GROUP BY category")
    List<Map<String, Object>> getUserUnreadCountByCategory(@Param("userId") Long userId);
    
    /**
     * 获取消息统计信息
     */
    @Select("SELECT " +
            "COUNT(*) as total_count, " +
            "SUM(CASE WHEN status = 0 THEN 1 ELSE 0 END) as unread_count, " +
            "SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) as read_count, " +
            "SUM(CASE WHEN DATE(create_time) = CURDATE() THEN 1 ELSE 0 END) as today_count " +
            "FROM unified_message " +
            "WHERE recipient_id = #{userId} AND is_delete = 0")
    Map<String, Object> getUserMessageStatistics(@Param("userId") Long userId);
    
    /**
     * 获取系统消息统计
     */
    @Select("SELECT " +
            "DATE(create_time) as date_key, " +
            "category, " +
            "COUNT(*) as count " +
            "FROM unified_message " +
            "WHERE create_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY) " +
            "AND sender_id IS NULL " +
            "GROUP BY DATE(create_time), category " +
            "ORDER BY date_key DESC")
    List<Map<String, Object>> getSystemMessageStatistics(@Param("days") int days);
    
    /**
     * 清理过期消息
     */
    @Select("DELETE FROM unified_message " +
            "WHERE expire_time IS NOT NULL AND expire_time < NOW() " +
            "LIMIT 1000")
    int cleanExpiredMessages();
    
    /**
     * 清理已删除消息
     */
    @Select("DELETE FROM unified_message " +
            "WHERE status = 2 AND update_time < DATE_SUB(NOW(), INTERVAL #{days} DAY) " +
            "LIMIT 1000")
    int cleanDeletedMessages(@Param("days") int days);
}
