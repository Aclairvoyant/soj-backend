package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;

/**
 * 分布式判题节点Mapper
 */
public interface DistributedJudgeNodeMapper extends BaseMapper<DistributedJudgeNode> {
    @org.apache.ibatis.annotations.Update("UPDATE distributed_judge_node SET isDelete=0 WHERE nodeId=#{nodeId} AND isDelete=1")
    int restoreDeleted(@org.apache.ibatis.annotations.Param("nodeId") String nodeId);
    @org.apache.ibatis.annotations.Select("SELECT COUNT(*) FROM distributed_judge_node WHERE nodeId=#{nodeId} AND isDelete=1")
    int countDeleted(@org.apache.ibatis.annotations.Param("nodeId") String nodeId);
}
