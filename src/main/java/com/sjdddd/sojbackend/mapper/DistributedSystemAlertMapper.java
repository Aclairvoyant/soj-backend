package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedSystemAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 系统告警Mapper
 */
@Mapper
public interface DistributedSystemAlertMapper extends BaseMapper<DistributedSystemAlert> {

    /**
     * 获取未处理的告警统计
     *
     * @return 统计数据
     */
    @Select("SELECT " +
            "alertLevel, " +
            "COUNT(*) as count " +
            "FROM distributed_system_alert " +
            "WHERE status = 0 AND isDelete = 0 " +
            "GROUP BY alertLevel " +
            "ORDER BY alertLevel DESC")
    List<Map<String, Object>> selectPendingAlertStats();

    /**
     * 获取指定时间范围内的告警统计
     *
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @return 统计数据
     */
    @Select("SELECT " +
            "alertType, " +
            "alertLevel, " +
            "COUNT(*) as count " +
            "FROM distributed_system_alert " +
            "WHERE createTime BETWEEN #{startTime} AND #{endTime} " +
            "AND isDelete = 0 " +
            "GROUP BY alertType, alertLevel " +
            "ORDER BY count DESC")
    List<Map<String, Object>> selectAlertStatsByTimeRange(@Param("startTime") Date startTime, 
                                                           @Param("endTime") Date endTime);

    /**
     * 获取节点告警统计
     *
     * @param nodeId 节点ID
     * @return 统计数据
     */
    @Select("SELECT " +
            "alertType, " +
            "alertLevel, " +
            "COUNT(*) as count, " +
            "MAX(createTime) as lastAlertTime " +
            "FROM distributed_system_alert " +
            "WHERE nodeId = #{nodeId} AND isDelete = 0 " +
            "GROUP BY alertType, alertLevel " +
            "ORDER BY lastAlertTime DESC")
    List<Map<String, Object>> selectAlertStatsByNodeId(@Param("nodeId") String nodeId);

    /**
     * 检查是否存在相同的未处理告警
     *
     * @param alertType 告警类型
     * @param nodeId    节点ID
     * @param minutes   时间窗口（分钟）
     * @return 告警数量
     */
    @Select("SELECT COUNT(*) " +
            "FROM distributed_system_alert " +
            "WHERE alertType = #{alertType} " +
            "AND (nodeId = #{nodeId} OR (#{nodeId} IS NULL AND nodeId IS NULL)) " +
            "AND status = 0 " +
            "AND isDelete = 0 " +
            "AND createTime >= DATE_SUB(NOW(), INTERVAL #{minutes} MINUTE)")
    int countSimilarPendingAlerts(@Param("alertType") String alertType, 
                                  @Param("nodeId") String nodeId, 
                                  @Param("minutes") int minutes);

    /**
     * 批量更新告警状态
     *
     * @param ids       告警ID列表
     * @param status    新状态
     * @param handlerId 处理人ID
     * @param handleNote 处理备注
     * @return 更新数量
     */
    @Update("<script>UPDATE distributed_system_alert " +
            "SET status = #{status}, " +
            "handlerId = #{handlerId}, " +
            "handleTime = NOW(), " +
            "handleNote = #{handleNote}, " +
            "updateTime = NOW() " +
            "WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> AND isDelete = 0 AND status = 0</script>")
    int batchUpdateAlertStatus(@Param("ids") List<Long> ids, 
                               @Param("status") Integer status,
                               @Param("handlerId") Long handlerId,
                               @Param("handleNote") String handleNote);
}