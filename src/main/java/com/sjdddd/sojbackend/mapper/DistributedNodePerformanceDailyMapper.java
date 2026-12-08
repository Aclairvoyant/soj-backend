package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodePerformanceDaily;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 节点性能日统计 Mapper
 */
@Repository
public interface DistributedNodePerformanceDailyMapper extends BaseMapper<DistributedNodePerformanceDaily> {

    /**
     * 获取指定日期范围内的统计数据
     *
     * @param nodeId    节点ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 统计数据列表
     */
    @Select("SELECT * FROM distributed_node_performance_daily " +
            "WHERE nodeId = #{nodeId} AND statDate >= #{startDate} AND statDate <= #{endDate} " +
            "ORDER BY statDate DESC")
    List<DistributedNodePerformanceDaily> selectByDateRange(@Param("nodeId") String nodeId,
                                                             @Param("startDate") Date startDate,
                                                             @Param("endDate") Date endDate);

    /**
     * 获取所有节点指定日期的统计数据
     *
     * @param statDate 统计日期
     * @return 统计数据列表
     */
    @Select("SELECT * FROM distributed_node_performance_daily " +
            "WHERE statDate = #{statDate} " +
            "ORDER BY nodeId")
    List<DistributedNodePerformanceDaily> selectByStatDate(@Param("statDate") Date statDate);

    /**
     * 获取节点性能趋势统计
     *
     * @param nodeId 节点ID
     * @param days   最近天数
     * @return 趋势统计数据
     */
    @Select("SELECT " +
            "statDate, " +
            "totalTasks, " +
            "successTasks, " +
            "failedTasks, " +
            "ROUND(successTasks * 100.0 / NULLIF(totalTasks, 0), 2) as successRate, " +
            "avgCpuUsage, " +
            "avgMemoryUsage, " +
            "avgDiskUsage, " +
            "avgResponseTime " +
            "FROM distributed_node_performance_daily " +
            "WHERE nodeId = #{nodeId} AND statDate >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY) " +
            "ORDER BY statDate DESC")
    List<Map<String, Object>> selectPerformanceTrend(@Param("nodeId") String nodeId, @Param("days") int days);

    /**
     * 获取集群整体性能统计
     *
     * @param statDate 统计日期
     * @return 集群统计数据
     */
    @Select("SELECT " +
            "COUNT(*) as nodeCount, " +
            "SUM(totalTasks) as clusterTotalTasks, " +
            "SUM(successTasks) as clusterSuccessTasks, " +
            "SUM(failedTasks) as clusterFailedTasks, " +
            "ROUND(AVG(avgCpuUsage), 2) as clusterAvgCpuUsage, " +
            "ROUND(AVG(avgMemoryUsage), 2) as clusterAvgMemoryUsage, " +
            "ROUND(AVG(avgDiskUsage), 2) as clusterAvgDiskUsage, " +
            "ROUND(AVG(avgResponseTime), 0) as clusterAvgResponseTime " +
            "FROM distributed_node_performance_daily " +
            "WHERE statDate = #{statDate}")
    Map<String, Object> selectClusterStats(@Param("statDate") Date statDate);

    /**
     * 删除过期的统计数据
     *
     * @param beforeDate 保留此日期之后的数据
     * @return 删除的记录数
     */
    @Delete("DELETE FROM distributed_node_performance_daily WHERE statDate < #{beforeDate}")
    int deleteBeforeDate(@Param("beforeDate") Date beforeDate);
}