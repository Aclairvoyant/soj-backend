package com.sjdddd.sojbackend.judge.strategy;

import com.sjdddd.sojbackend.judge.codesandbox.model.SubtaskResult;
import com.sjdddd.sojbackend.model.dto.question.SubtaskConfig;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 子任务依赖关系解析器
 * 处理复杂的子任务依赖逻辑和循环依赖检测
 */
@Slf4j
public class SubtaskDependencyResolver {

    /**
     * 验证并解决子任务依赖关系
     * 
     * @param subtaskConfigs 子任务配置列表
     * @param subtaskResults 子任务结果列表
     * @return 解决依赖关系后的子任务结果列表
     */
    public List<SubtaskResult> resolveDependencies(List<SubtaskConfig> subtaskConfigs, 
                                                  List<SubtaskResult> subtaskResults) {
        
        // 创建配置映射
        Map<Integer, SubtaskConfig> configMap = subtaskConfigs.stream()
            .collect(Collectors.toMap(SubtaskConfig::getSubtaskNumber, config -> config));
        
        // 创建结果映射
        Map<Integer, SubtaskResult> resultMap = subtaskResults.stream()
            .collect(Collectors.toMap(SubtaskResult::getSubtaskNumber, result -> result));
        
        // 1. 检测循环依赖
        if (hasCyclicDependency(subtaskConfigs)) {
            log.error("检测到子任务循环依赖，将忽略所有依赖关系");
            throw new IllegalArgumentException("子任务存在循环依赖");
        }
        
        // 2. 按拓扑顺序处理依赖关系
        List<Integer> topologicalOrder = getTopologicalOrder(subtaskConfigs);
        log.debug("子任务拓扑排序结果: {}", topologicalOrder);
        
        // 3. 按顺序应用依赖关系
        for (Integer subtaskNumber : topologicalOrder) {
            SubtaskConfig config = configMap.get(subtaskNumber);
            SubtaskResult result = resultMap.get(subtaskNumber);
            
            if (config != null && result != null && Boolean.TRUE.equals(config.getEnableDependency())) {
                applyDependencyToSubtask(config, result, resultMap);
            }
        }
        
        return new ArrayList<>(resultMap.values());
    }
    
    /**
     * 检测是否存在循环依赖
     */
    private boolean hasCyclicDependency(List<SubtaskConfig> subtaskConfigs) {
        Map<Integer, List<Integer>> dependencyGraph = buildDependencyGraph(subtaskConfigs);
        Set<Integer> visited = new HashSet<>();
        Set<Integer> recursionStack = new HashSet<>();
        
        for (Integer subtaskNumber : dependencyGraph.keySet()) {
            if (hasCyclicDependencyUtil(subtaskNumber, dependencyGraph, visited, recursionStack)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * DFS检测循环依赖的辅助方法
     */
    private boolean hasCyclicDependencyUtil(Integer subtaskNumber, 
                                           Map<Integer, List<Integer>> graph,
                                           Set<Integer> visited, 
                                           Set<Integer> recursionStack) {
        visited.add(subtaskNumber);
        recursionStack.add(subtaskNumber);
        
        List<Integer> dependencies = graph.get(subtaskNumber);
        if (dependencies != null) {
            for (Integer dependency : dependencies) {
                if (!visited.contains(dependency)) {
                    if (hasCyclicDependencyUtil(dependency, graph, visited, recursionStack)) {
                        return true;
                    }
                } else if (recursionStack.contains(dependency)) {
                    log.error("检测到循环依赖: {} -> {}", subtaskNumber, dependency);
                    return true;
                }
            }
        }
        
        recursionStack.remove(subtaskNumber);
        return false;
    }
    
    /**
     * 构建依赖关系图
     */
    private Map<Integer, List<Integer>> buildDependencyGraph(List<SubtaskConfig> subtaskConfigs) {
        Map<Integer, List<Integer>> graph = new HashMap<>();
        
        for (SubtaskConfig config : subtaskConfigs) {
            if (Boolean.TRUE.equals(config.getEnableDependency()) && 
                config.getDependencies() != null && !config.getDependencies().isEmpty()) {
                graph.put(config.getSubtaskNumber(), new ArrayList<>(config.getDependencies()));
            } else {
                graph.put(config.getSubtaskNumber(), new ArrayList<>());
            }
        }
        
        return graph;
    }
    
    /**
     * 获取拓扑排序顺序
     * 确保依赖的子任务先被处理
     */
    public List<Integer> getTopologicalOrder(List<SubtaskConfig> configs) {
        var dependencies=buildDependencyGraph(configs);
        Map<Integer,List<Integer>> dependents=new HashMap<>();Map<Integer,Integer> degree=new HashMap<>();
        for(Integer id:dependencies.keySet()){degree.put(id,dependencies.get(id).size());dependents.put(id,new ArrayList<>());}
        dependencies.forEach((id,deps)->deps.forEach(dep->dependents.computeIfAbsent(dep,k->new ArrayList<>()).add(id)));
        Queue<Integer> ready=new java.util.PriorityQueue<>();degree.forEach((id,n)->{if(n==0)ready.add(id);});
        List<Integer> order=new ArrayList<>();
        while(!ready.isEmpty()){int id=ready.remove();order.add(id);for(Integer child:dependents.getOrDefault(id,List.of())){int n=degree.merge(child,-1,Integer::sum);if(n==0)ready.add(child);}}
        if(order.size()!=configs.size())throw new IllegalArgumentException("子任务存在循环或缺失依赖");return order;
    }

    /**
     * 对单个子任务应用依赖关系
     */
    private void applyDependencyToSubtask(SubtaskConfig config, SubtaskResult result, 
                                         Map<Integer, SubtaskResult> resultMap) {
        if (config.getDependencies() == null || config.getDependencies().isEmpty()) {
            return;
        }
        
        // 检查所有依赖是否满足
        boolean allDependenciesSatisfied = true;
        List<String> unsatisfiedDependencies = new ArrayList<>();
        
        for (Integer dependencyNumber : config.getDependencies()) {
            SubtaskResult dependencyResult = resultMap.get(dependencyNumber);
            
            if (dependencyResult == null) {
                allDependenciesSatisfied = false;
                unsatisfiedDependencies.add("子任务" + dependencyNumber + "不存在");
            } else if (!isDependencySatisfied(dependencyResult, config)) {
                allDependenciesSatisfied = false;
                unsatisfiedDependencies.add("子任务" + dependencyNumber + "未满足要求");
            }
        }
        
        if (!allDependenciesSatisfied) {
            log.info("子任务{}的依赖关系未满足: {}，清零得分", 
                    config.getSubtaskNumber(), String.join(", ", unsatisfiedDependencies));
            
            // 清零得分
            result.setScore(0);
            result.setScoreRate(0.0);
            result.setStatus("FAILED");
            
            // 可以选择添加失败原因
            // result.setFailureReason("依赖关系未满足: " + String.join(", ", unsatisfiedDependencies));
        } else {
            log.debug("子任务{}的依赖关系已满足", config.getSubtaskNumber());
        }
    }
    
    /**
     * 判断依赖是否满足
     * 可以根据具体需求定制依赖满足的条件
     */
    private boolean isDependencySatisfied(SubtaskResult dependencyResult, SubtaskConfig currentConfig) {
        // 默认策略：依赖的子任务必须完全通过
        if ("PASSED".equals(dependencyResult.getStatus())) {
            return true;
        }
        
        // 可以根据配置定制更复杂的依赖条件
        // 例如：某些子任务只需要部分通过即可满足依赖
        String dependencyType = getDependencyType(currentConfig);
        
        switch (dependencyType) {
            case "STRICT":
                // 严格模式：必须完全通过
                return "PASSED".equals(dependencyResult.getStatus());
                
            case "PARTIAL":
                // 部分模式：得分超过50%即可
                return dependencyResult.getScoreRate() != null && dependencyResult.getScoreRate() >= 0.5;
                
            case "ANY":
                // 宽松模式：有任何得分即可
                return dependencyResult.getScore() != null && dependencyResult.getScore() > 0;
                
            default:
                return "PASSED".equals(dependencyResult.getStatus());
        }
    }
    
    /**
     * 获取依赖类型（可以从配置中扩展）
     */
    private String getDependencyType(SubtaskConfig config) {
        // 默认为严格模式
        // 可以从配置中读取依赖类型
        return "STRICT";
    }
    
    /**
     * 验证子任务配置的合理性
     */
    public ValidationResult validateSubtaskConfigs(List<SubtaskConfig> subtaskConfigs) {
        ValidationResult result = new ValidationResult();
        
        // 检查子任务编号是否重复
        Set<Integer> subtaskNumbers = new HashSet<>();
        for (SubtaskConfig config : subtaskConfigs) {
            if (subtaskNumbers.contains(config.getSubtaskNumber())) {
                result.addError("子任务编号重复: " + config.getSubtaskNumber());
            }
            subtaskNumbers.add(config.getSubtaskNumber());
        }
        
        // 检查依赖的子任务是否存在
        for (SubtaskConfig config : subtaskConfigs) {
            if (config.getDependencies() != null) {
                for (Integer dependency : config.getDependencies()) {
                    if (!subtaskNumbers.contains(dependency)) {
                        result.addError("子任务" + config.getSubtaskNumber() + 
                                       "依赖的子任务" + dependency + "不存在");
                    }
                }
            }
        }
        
        // 检查循环依赖
        if (hasCyclicDependency(subtaskConfigs)) {
            result.addError("存在循环依赖");
        }
        
        return result;
    }
    
    /**
     * 验证结果类
     */
    public static class ValidationResult {
        private List<String> errors = new ArrayList<>();
        private List<String> warnings = new ArrayList<>();
        
        public void addError(String error) {
            errors.add(error);
        }
        
        public void addWarning(String warning) {
            warnings.add(warning);
        }
        
        public boolean hasErrors() {
            return !errors.isEmpty();
        }
        
        public boolean hasWarnings() {
            return !warnings.isEmpty();
        }
        
        public List<String> getErrors() {
            return errors;
        }
        
        public List<String> getWarnings() {
            return warnings;
        }
    }
    
}