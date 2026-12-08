package com.sjdddd.sojbackend.judge.strategy;

import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import lombok.Data;

import java.util.List;

/**
 * @Author: 沈佳栋
 * @Description: 上下文，传递的参数
 * @DateTime: 2024/3/7 20:31
 **/

@Data
public class JudgeContext {
    private Integer contestFullScore;

    private JudgeInfo judgeInfo;

    private List<String> inputList;

    private List<String> outputList;

    private List<JudgeCase> judgeCaseList;

    private Question question;

    private QuestionSubmit questionSubmit;

    // 比赛相关信息
    private Contest contest;
    
    private ContestSubmission contestSubmission;
    
    // 是否为比赛判题
    private boolean isContestJudge = false;

}
