package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodeMonitor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 节点监控数据Mapper
 */
@Mapper
public interface DistributedNodeMonitorMapper extends BaseMapper<DistributedNodeMonitor> {

    /**
     * 获取节点最近的监控数据
     *
     * @param nodeId 节点ID
     * @param limit  数量限制
     * @return 监控数据列表
     */
    @Select("SELECT * FROM distributed_node_monitor WHERE nodeId = #{nodeId} ORDER BY recordTime DESC LIMIT #{limit}")
    List<DistributedNodeMonitor> selectRecentByNodeId(@Param("nodeId") String nodeId, @Param("limit") int limit);

    /**
     * 获取指定时间范围内的监控数据
     *
     * @param nodeId    节点ID
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @return 监控数据列表
     */
    @Select("SELECT * FROM distributed_node_monitor WHERE nodeId = #{nodeId} AND recordTime BETWEEN #{startTime} AND #{endTime} ORDER BY recordTime")
    List<DistributedNodeMonitor> selectByTimeRange(@Param("nodeId") String nodeId,
                                                   @Param("startTime") Date startTime,
                                                   @Param("endTime") Date endTime);

    /**
     * 获取所有节点的最新监控数据统计
     *
     * @return 统计数据
     */
    @Select("SELECT " +
            "nodeId, " +
            "AVG(cpuUsage) as avgCpuUsage, " +
            "AVG(memoryUsage) as avgMemoryUsage, " +
            "AVG(diskUsage) as avgDiskUsage, " +
            "AVG(activeTasks) as totalActiveTasks, " +
            "MAX(recordTime) as lastRecordTime " +
            "FROM distributed_node_monitor " +
            "WHERE recordTime >= DATE_SUB(NOW(), INTERVAL 5 MINUTE) " +
            "GROUP BY nodeId")
    List<Map<String, Object>> selectRecentStats();

    @Select("SELECT DISTINCT nodeId FROM distributed_node_monitor WHERE recordTime >= #{start} AND recordTime < #{end}")
    List<String> selectNodeIdsInRange(@Param("start") Date start, @Param("end") Date end);

    @Select("SELECT * FROM distributed_node_monitor WHERE nodeId = #{nodeId} AND recordTime < #{start} ORDER BY recordTime DESC LIMIT 1")
    DistributedNodeMonitor selectBaseline(@Param("nodeId") String nodeId, @Param("start") Date start);

    /**
     * 清理过期的监控数据
     *
     * @param beforeTime 清理此时间之前的数据
     * @return 清理的记录数
     */
    @Delete("DELETE FROM distributed_node_monitor WHERE recordTime < #{beforeTime}")
    int deleteBeforeTime(@Param("beforeTime") Date beforeTime);
}
