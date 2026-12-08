package com.sjdddd.sojbackend.judge.strategy;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import com.sjdddd.sojbackend.model.dto.question.JudgeConfig;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;

import java.util.List;

/**
 * 默认判题策略（空安全、支持比例计分、规范化尾部空白比对）
 */
public class DefaultJudgeStrategy implements JudgeStrategy {

    protected long getExtraTimeAllowanceMs() {
        return 0L;
    }

    @Override
    public JudgeInfo doJudge(JudgeContext judgeContext) {
        JudgeInfo sandboxInfo = judgeContext.getJudgeInfo();
        long memory = sandboxInfo != null && sandboxInfo.getMemory() != null ? sandboxInfo.getMemory() : 0L;
        long time = sandboxInfo != null && sandboxInfo.getTime() != null ? sandboxInfo.getTime() : 0L;

        List<String> inputList = judgeContext.getInputList();
        List<String> outputList = judgeContext.getOutputList();
        Question question = judgeContext.getQuestion();
        List<JudgeCase> judgeCaseList = judgeContext.getJudgeCaseList();

        JudgeInfo response = new JudgeInfo();
        response.setMemory(memory);
        response.setTime(time);
        response.setScore(0);
        if (!com.sjdddd.sojbackend.judge.JudgeCases.valid(judgeCaseList)) {
            response.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
            return response;
        }

        // 1. 沙箱已返回编译错误 / 运行时错误 / 超时 / 危险操作等明确状态时直接透传
        if (sandboxInfo != null && StrUtil.isNotBlank(sandboxInfo.getMessage())
                && !JudgeInfoMessageEnum.ACCEPTED.getValue().equals(sandboxInfo.getMessage())
                && !JudgeInfoMessageEnum.ACCEPTED.getText().equals(sandboxInfo.getMessage())) {
            response.setMessage(sandboxInfo.getMessage());
            return response;
        }

        // 2. 校验题目资源限制（空安全）
        JudgeConfig judgeConfig = parseJudgeConfig(question != null ? question.getJudgeConfig() : null);
        Long memoryLimit = judgeConfig != null ? judgeConfig.getMemoryLimit() : null;
        Long timeLimit = judgeConfig != null ? judgeConfig.getTimeLimit() : null;

        if (memoryLimit != null && memoryLimit > 0 && memory > memoryLimit) {
            response.setMessage(JudgeInfoMessageEnum.MEMORY_LIMIT_EXCEEDED.getValue());
            return response;
        }
        long effectiveTime = Math.max(0L, time - getExtraTimeAllowanceMs());
        if (timeLimit != null && timeLimit > 0 && effectiveTime > timeLimit) {
            response.setMessage(JudgeInfoMessageEnum.TIME_LIMIT_EXCEEDED.getValue());
            return response;
        }

        // 3. 逐组比对测试用例输出，并累计通过测试点数用于 OI/IOI 比例计分
        int totalCases = judgeCaseList.size();
        int outputCount = outputList != null ? outputList.size() : 0;
        int passedCases = 0;
        for (int i = 0; i < totalCases; i++) {
            if (i >= outputCount) {
                break;
            }
            String expected = normalizeOutput(judgeCaseList.get(i).getOutput());
            String actual = normalizeOutput(outputList.get(i));
            if (outputList.get(i) != null && expected.equals(actual)) {
                passedCases++;
            }
        }

        int proportionalScore = (int) Math.round((passedCases * 100.0) / totalCases);
        response.setScore(proportionalScore);

        if (outputList == null || inputList == null || outputList.size() != totalCases
                || inputList.size() != totalCases || passedCases != totalCases) {
            response.setMessage(JudgeInfoMessageEnum.WRONG_ANSWER.getValue());
            return response;
        }

        response.setMessage(JudgeInfoMessageEnum.ACCEPTED.getValue());
        response.setScore(100);
        return response;
    }

    private JudgeConfig parseJudgeConfig(String judgeConfigStr) {
        if (StrUtil.isBlank(judgeConfigStr)) {
            return null;
        }
        try {
            return JSONUtil.toBean(judgeConfigStr, JudgeConfig.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String normalizeOutput(String output) {
        if (output == null) {
            return "";
        }
        return output.replace("\r\n", "\n").stripTrailing();
    }
}
