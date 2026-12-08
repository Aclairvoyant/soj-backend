package com.sjdddd.sojbackend.distributed.service;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;

/**
 * 分布式判题任务服务接口
 */
public interface DistributedJudgeTaskService {
    
    /**
     * 在指定节点执行判题任务
     *
     * @param node 判题节点
     * @param request 执行请求
     * @return 执行结果
     */
    ExecuteCodeResponse executeTask(DistributedJudgeNode node, ExecuteCodeRequest request);
    
    /**
     * 检查节点是否可用
     *
     * @param node 判题节点
     * @return 是否可用
     */
    boolean isNodeAvailable(DistributedJudgeNode node);
    
    /**
     * 获取节点当前负载信息
     *
     * @param nodeId 节点ID
     * @return 负载信息
     */
    NodeLoadInfo getNodeLoad(String nodeId);
    
    /**
     * 节点负载信息
     */
    class NodeLoadInfo {
        private double cpuUsage;
        private double memoryUsage;
        private double diskUsage;
        private int activeTasks;
        private long lastUpdate;

        // Getters and Setters
        public double getCpuUsage() { return cpuUsage; }
        public void setCpuUsage(double cpuUsage) { this.cpuUsage = cpuUsage; }
        
        public double getMemoryUsage() { return memoryUsage; }
        public void setMemoryUsage(double memoryUsage) { this.memoryUsage = memoryUsage; }
        
        public double getDiskUsage() { return diskUsage; }
        public void setDiskUsage(double diskUsage) { this.diskUsage = diskUsage; }
        
        public int getActiveTasks() { return activeTasks; }
        public void setActiveTasks(int activeTasks) { this.activeTasks = activeTasks; }
        
        public long getLastUpdate() { return lastUpdate; }
        public void setLastUpdate(long lastUpdate) { this.lastUpdate = lastUpdate; }
    }
}