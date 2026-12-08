package com.sjdddd.sojbackend.judge;

import com.sjdddd.sojbackend.judge.strategy.*;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import org.springframework.stereotype.Service;

/**
 * @Author: 沈佳栋
 * @Description: 判题策略管理
 * @DateTime: 2024/3/7 20:55
 **/

@Service
public class JudgeManager {

    /**
     * 执行判题
     * @param judgeContext
     * @return
     */
    JudgeInfo doJudge(JudgeContext judgeContext) {
        // 检查是否为比赛判题
        if (judgeContext.isContestJudge()) {
            return new ContestJudgeStrategy().doJudge(judgeContext);
        }
        
        // 普通判题策略
        QuestionSubmit questionSubmit = judgeContext.getQuestionSubmit();
        String language = questionSubmit.getLanguage();
        JudgeStrategy judgeStrategy = new DefaultJudgeStrategy();
        if ("java".equalsIgnoreCase(language)) {
            judgeStrategy = new JavaJudgeStrategy();
        }
        return judgeStrategy.doJudge(judgeContext);
    }
}
