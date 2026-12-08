package com.sjdddd.sojbackend.judge.strategy;

import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.judge.codesandbox.model.SubtaskResult;
import com.sjdddd.sojbackend.judge.codesandbox.model.TestCaseResult;
import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import com.sjdddd.sojbackend.model.dto.question.JudgeConfig;
import com.sjdddd.sojbackend.model.dto.question.SubtaskConfig;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 子任务得分计算器
 * 专门处理OI和IOI赛制的复杂子任务得分逻辑
 */
@Slf4j
public class SubtaskScoreCalculator {

    /**
     * 计算子任务得分
     * 
     * @param judgeInfo 基础判题结果
     * @param judgeConfig 判题配置
     * @param judgeCaseList 测试用例列表
     * @param inputList 输入列表
     * @param outputList 代码输出列表
     * @return 包含子任务得分详情的判题结果
     */
    public JudgeInfo calculateSubtaskScores(JudgeInfo judgeInfo, JudgeConfig judgeConfig, 
                                          List<JudgeCase> judgeCaseList, 
                                          List<String> inputList, List<String> outputList) {
        
        if(judgeInfo==null)judgeInfo=new JudgeInfo();
        if(judgeCaseList==null)judgeCaseList=List.of();
        if(outputList==null)outputList=List.of();
        JudgeInfo result = new JudgeInfo();
        result.setMessage(judgeInfo.getMessage());
        result.setMemory(judgeInfo.getMemory());
        result.setTime(judgeInfo.getTime());
        
        // 如果没有启用子任务模式或者配置为空，使用简单计分
        if (judgeConfig == null || !Boolean.TRUE.equals(judgeConfig.getEnableSubtasks()) 
            || judgeConfig.getSubtasks() == null || judgeConfig.getSubtasks().isEmpty()) {
            result.setScore(calculateSimpleScore(judgeInfo, judgeCaseList, outputList));
            return result;
        }
        
        try {
            // 1. 生成测试点结果
            List<TestCaseResult> testCaseResults = generateTestCaseResults(
                judgeInfo, judgeCaseList, inputList, outputList);
            result.setTestCaseResults(testCaseResults);
            
            // 2. 计算子任务得分
            List<SubtaskResult> subtaskResults = calculateSubtaskResults(
                judgeConfig.getSubtasks(), testCaseResults);
            
            // 3. 应用依赖关系
            applySubtaskDependenciesWithResolver(judgeConfig.getSubtasks(),subtaskResults);
            
            // 4. 计算总分
            int totalScore = calculateTotalScore(subtaskResults, judgeConfig.getScoringMethod());
            result.setScore(totalScore);
            
            // 5. 生成子任务得分JSON
            String subtaskScoresJson = JSONUtil.toJsonStr(subtaskResults);
            result.setSubtaskScores(subtaskScoresJson);
            
            // 6. 更新整体状态
            updateOverallStatus(result, subtaskResults, totalScore, judgeConfig.getTotalScore());
            
            log.info("子任务得分计算完成，总分: {}/{}, 子任务数: {}", 
                totalScore, judgeConfig.getTotalScore(), subtaskResults.size());
            
        } catch (Exception e) {
            log.error("子任务得分计算异常", e);
            result.setScore(0);
            result.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
        }
        
        return result;
    }
    
    /**
     * 生成测试点结果
     */
    private List<TestCaseResult> generateTestCaseResults(JudgeInfo judgeInfo, 
                                                       List<JudgeCase> judgeCaseList, 
                                                       List<String> inputList, 
                                                       List<String> outputList) {
        List<TestCaseResult> results = new ArrayList<>();
        
        for (int i = 0; i < judgeCaseList.size(); i++) {
            JudgeCase judgeCase = judgeCaseList.get(i);
            TestCaseResult caseResult = new TestCaseResult();
            
            caseResult.setCaseNumber(judgeCase.getCaseNumber() != null ? judgeCase.getCaseNumber() : i + 1);
            caseResult.setSubtaskNumber(judgeCase.getSubtaskNumber() != null ? judgeCase.getSubtaskNumber() : 0);
            caseResult.setTime(judgeInfo.getTime());
            caseResult.setMemory(judgeInfo.getMemory());
            
            // 设置满分
            caseResult.setFullScore(judgeCase.getScore() != null ? judgeCase.getScore() : 0);
            
            // 判断测试点是否通过
            if (i < outputList.size() && java.util.Objects.equals(normalize(judgeCase.getOutput()),normalize(outputList.get(i)))) {
                caseResult.setPassed(true);
                caseResult.setStatus(JudgeInfoMessageEnum.ACCEPTED.getValue());
                caseResult.setScore(caseResult.getFullScore());
            } else {
                caseResult.setPassed(false);
                caseResult.setStatus(JudgeInfoMessageEnum.WRONG_ANSWER.getValue());
                caseResult.setScore(0);
                if (i >= outputList.size()) {
                    caseResult.setErrorMessage("输出数量不足");
                } else {
                    caseResult.setErrorMessage("输出不匹配");
                }
            }
            
            results.add(caseResult);
        }
        
        return results;
    }
    
    /**
     * 计算子任务结果
     */
    private List<SubtaskResult> calculateSubtaskResults(List<SubtaskConfig> subtaskConfigs, 
                                                      List<TestCaseResult> testCaseResults) {
        List<SubtaskResult> results = new ArrayList<>();
        
        for (SubtaskConfig config : subtaskConfigs) {
            SubtaskResult subtaskResult = new SubtaskResult();
            subtaskResult.setSubtaskNumber(config.getSubtaskNumber());
            subtaskResult.setSubtaskName(config.getSubtaskName());
            if(config.getScore()==null || config.getScore()<0) throw new IllegalArgumentException("子任务分数无效");
            subtaskResult.setFullScore(config.getScore());
            subtaskResult.setDependencies(config.getDependencies());
            subtaskResult.setEnableDependency(config.getEnableDependency());
            subtaskResult.setScoringMethod(config.getScoringMethod());
            
            // 获取该子任务的所有测试点
            List<TestCaseResult> subtaskCases = getSubtaskTestCases(config, testCaseResults);
            subtaskResult.setTestCaseNumbers(
                subtaskCases.stream().map(TestCaseResult::getCaseNumber).collect(Collectors.toList()));
            subtaskResult.setTotalCases(subtaskCases.size());
            
            // 统计通过的测试点
            List<TestCaseResult> passedCases = subtaskCases.stream()
                .filter(TestCaseResult::getPassed)
                .collect(Collectors.toList());
            subtaskResult.setPassedCases(passedCases.size());
            
            // 根据计分方式计算得分
            int score = calculateSubtaskScore(config, subtaskCases);
            subtaskResult.setScore(score);
            subtaskResult.setScoreRate(config.getScore()>0 ? (double) score / config.getScore() : 0.0);
            
            // 设置状态
            if (score == config.getScore()) {
                subtaskResult.setStatus("PASSED");
            } else if (score > 0) {
                subtaskResult.setStatus("PARTIAL");
            } else {
                subtaskResult.setStatus("FAILED");
            }
            
            results.add(subtaskResult);
        }
        
        return results;
    }
    
    /**
     * 获取子任务的测试点
     */
    private List<TestCaseResult> getSubtaskTestCases(SubtaskConfig config, List<TestCaseResult> allCases) {
        if (config.getTestCaseRange() != null && !config.getTestCaseRange().isEmpty()) {
            // 使用范围筛选
            List<Integer> range = config.getTestCaseRange();
            int start = range.get(0);
            int end = range.size() > 1 ? range.get(1) : start;
            
            return allCases.stream()
                .filter(testCase -> {
                    int caseNum = testCase.getCaseNumber();
                    return caseNum >= start && caseNum <= end;
                })
                .collect(Collectors.toList());
        } else {
            // 按子任务编号筛选
            return allCases.stream()
                .filter(testCase -> config.getSubtaskNumber().equals(testCase.getSubtaskNumber()))
                .collect(Collectors.toList());
        }
    }
    
    /**
     * 计算单个子任务得分
     */
    private int calculateSubtaskScore(SubtaskConfig config, List<TestCaseResult> testCases) {
        if (testCases.isEmpty()) {
            return 0;
        }
        
        String scoringMethod = config.getScoringMethod() != null ? config.getScoringMethod() : "ALL_OR_NOTHING";
        
        switch (scoringMethod) {
            case "ALL_OR_NOTHING":
                // OI传统模式：全部通过才得分
                return testCases.stream().allMatch(TestCaseResult::getPassed) ? config.getScore() : 0;
                
            case "PROPORTIONAL":
                // IOI模式：按通过比例得分
                long passedCount = testCases.stream().mapToLong(testCase -> testCase.getPassed() ? 1 : 0).sum();
                return (int) Math.round((double) config.getScore() * passedCount / testCases.size());
                
            case "FIRST_FAIL":
                // 遇到第一个失败就停止，前面通过的按比例得分
                int consecutivePassed = 0;
                for (TestCaseResult testCase : testCases) {
                    if (testCase.getPassed()) {
                        consecutivePassed++;
                    } else {
                        break;
                    }
                }
                return (int) Math.round((double) config.getScore() * consecutivePassed / testCases.size());
                
            case "MIN_CASE":
                // 取最低测试点得分作为子任务得分
                int minScore = testCases.stream().mapToInt(TestCaseResult::getScore).min().orElse(0);
                return testCases.get(0).getFullScore()>0 ? (int) Math.round((double) config.getScore() * minScore / testCases.get(0).getFullScore()) : 0;
                
            default:
                return 0;
        }
    }
    
    /**
     * 应用子任务依赖关系
     */
    private void applySubtaskDependencies(List<SubtaskResult> subtaskResults) {
        // 如果没有启用依赖关系的子任务，直接返回
        boolean hasDependencies = subtaskResults.stream()
            .anyMatch(result -> Boolean.TRUE.equals(result.getEnableDependency()) && 
                               result.getDependencies() != null && !result.getDependencies().isEmpty());
        
        if (!hasDependencies) {
            return;
        }
        
        // 使用专业的依赖解析器处理复杂依赖关系
        // 注意：这里需要SubtaskConfig信息，但当前方法只有SubtaskResult
        // 为了简化，保留原有逻辑，但增加更好的错误处理
        Map<Integer, SubtaskResult> subtaskMap = subtaskResults.stream()
            .collect(Collectors.toMap(SubtaskResult::getSubtaskNumber, r -> r));
            
        for (SubtaskResult result : subtaskResults) {
            if (Boolean.TRUE.equals(result.getEnableDependency()) && 
                result.getDependencies() != null && !result.getDependencies().isEmpty()) {
                
                // 检查所有依赖的子任务是否全部通过
                List<String> unsatisfiedDependencies = new ArrayList<>();
                boolean allDependenciesPassed = true;
                
                for (Integer depNum : result.getDependencies()) {
                    SubtaskResult depResult = subtaskMap.get(depNum);
                    if (depResult == null) {
                        unsatisfiedDependencies.add("子任务" + depNum + "不存在");
                        allDependenciesPassed = false;
                    } else if (!"PASSED".equals(depResult.getStatus())) {
                        unsatisfiedDependencies.add("子任务" + depNum + "未通过");
                        allDependenciesPassed = false;
                    }
                }
                
                if (!allDependenciesPassed) {
                    // 如果依赖不满足，清零得分
                    result.setScore(0);
                    result.setScoreRate(0.0);
                    result.setStatus("FAILED");
                    log.info("子任务{}因依赖关系未满足被清零: {}", 
                            result.getSubtaskNumber(), String.join(", ", unsatisfiedDependencies));
                }
            }
        }
    }
    
    /**
     * 使用依赖解析器应用复杂依赖关系
     * 当有完整的SubtaskConfig信息时使用此方法
     */
    public void applySubtaskDependenciesWithResolver(List<SubtaskConfig> subtaskConfigs, 
                                                    List<SubtaskResult> subtaskResults) {
        if (subtaskConfigs == null || subtaskConfigs.isEmpty()) {
            return;
        }
        
        SubtaskDependencyResolver resolver = new SubtaskDependencyResolver();
        
        // 验证配置
        SubtaskDependencyResolver.ValidationResult validationResult = resolver.validateSubtaskConfigs(subtaskConfigs);
        if (validationResult.hasErrors()) {
            log.error("子任务配置验证失败: {}", validationResult.getErrors());
            throw new IllegalArgumentException("子任务配置无效: "+validationResult.getErrors());
        }
        
        if (validationResult.hasWarnings()) {
            log.warn("子任务配置警告: {}", validationResult.getWarnings());
        }
        
        // 应用依赖关系
        resolver.resolveDependencies(subtaskConfigs, subtaskResults);
    }
    
    /**
     * 计算总分
     */
    private int calculateTotalScore(List<SubtaskResult> subtaskResults, String scoringMethod) {
        if (subtaskResults.isEmpty()) {
            return 0;
        }
        
        String method = scoringMethod != null ? scoringMethod : "SUM";
        
        switch (method) {
            case "SUM":
                return subtaskResults.stream().mapToInt(SubtaskResult::getScore).sum();
                
            case "MIN":
                return subtaskResults.stream().mapToInt(SubtaskResult::getScore).min().orElse(0);
                
            case "WEIGHTED":
                // 暂时使用简单相加，后续可扩展加权计算
                return subtaskResults.stream().mapToInt(SubtaskResult::getScore).sum();
                
            default:
                return subtaskResults.stream().mapToInt(SubtaskResult::getScore).sum();
        }
    }
    
    /**
     * 更新整体判题状态
     */
    private void updateOverallStatus(JudgeInfo result, List<SubtaskResult> subtaskResults, 
                                   int totalScore, Integer fullScore) {
        if (fullScore == null || fullScore <= 0) {
            return;
        }
        
        if (totalScore == fullScore) {
            result.setMessage(JudgeInfoMessageEnum.ACCEPTED.getValue());
        } else if (totalScore > 0) {
            result.setMessage(JudgeInfoMessageEnum.PARTIALLY_ACCEPTED.getValue());
        } else {
            // 保持原有错误状态，或设为Wrong Answer
            if (JudgeInfoMessageEnum.ACCEPTED.getValue().equals(result.getMessage())) {
                result.setMessage(JudgeInfoMessageEnum.WRONG_ANSWER.getValue());
            }
        }
    }
    
    /**
     * 简单计分模式（不使用子任务）
     */
    private String normalize(String value) {return value==null?"":value.stripTrailing();}

    private int calculateSimpleScore(JudgeInfo judgeInfo, List<JudgeCase> judgeCaseList, List<String> outputList) {
        String message = judgeInfo.getMessage();
        
        // 如果是系统错误、编译错误等，直接返回0
        if (JudgeInfoMessageEnum.RUNTIME_ERROR.getValue().equals(message) ||
            JudgeInfoMessageEnum.COMPILE_ERROR.getValue().equals(message) ||
            JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(message)) {
            return 0;
        }
        
        // 检查所有测试点是否通过
        if (outputList.size() != judgeCaseList.size()) {
            return 0;
        }
        
        for (int i = 0; i < judgeCaseList.size(); i++) {
            JudgeCase judgeCase = judgeCaseList.get(i);
            if (!java.util.Objects.equals(normalize(judgeCase.getOutput()),normalize(outputList.get(i)))) {
                return 0;
            }
        }
        
        // 全部通过
        return judgeInfo.getScore() != null ? judgeInfo.getScore() : 100;
    }
    
}