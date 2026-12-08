package com.sjdddd.sojbackend.contestTest;

import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.judge.strategy.ContestJudgeStrategy;
import com.sjdddd.sojbackend.judge.strategy.JudgeContext;
import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import com.sjdddd.sojbackend.service.impl.ContestJudgeServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 比赛判题策略与状态机离线单元测试
 */
class ContestTest {

    private final ContestJudgeStrategy strategy = new ContestJudgeStrategy();

    private JudgeContext buildContext(int contestType, List<String> expected, List<String> actual, String sandboxMessage) {
        long now = System.currentTimeMillis();
        Contest contest = new Contest();
        contest.setId(1L);
        contest.setType(contestType);
        contest.setStartTime(new Date(now - 60_000L));
        contest.setEndTime(new Date(now + 3_600_000L));
        contest.setPenaltyTime(20);

        ContestSubmission submission = new ContestSubmission();
        submission.setId(100L);
        submission.setContestId(1L);
        submission.setUserId(10L);
        submission.setQuestionId(20L);
        submission.setLanguage("cpp");
        submission.setIsVirtual(0);
        submission.setSubmitTime(new Date(now));

        Question question = new Question();
        question.setId(20L);
        question.setJudgeConfig("{\"timeLimit\":1000,\"memoryLimit\":262144}");

        JudgeInfo sandboxInfo = new JudgeInfo();
        sandboxInfo.setMessage(sandboxMessage);
        sandboxInfo.setTime(50L);
        sandboxInfo.setMemory(1024L);

        List<JudgeCase> cases = expected.stream().map(out -> {
            JudgeCase c = new JudgeCase();
            c.setInput("1 2");
            c.setOutput(out);
            return c;
        }).toList();

        JudgeContext ctx = new JudgeContext();
        ctx.setContest(contest);
        ctx.setContestSubmission(submission);
        ctx.setQuestion(question);
        ctx.setJudgeInfo(sandboxInfo);
        ctx.setJudgeCaseList(cases);
        ctx.setInputList(expected.stream().map(x -> "1 2").toList());
        ctx.setOutputList(actual);
        ctx.setContestJudge(true);
        return ctx;
    }

    @Test
    void oiAcceptedScoresFullPointsInsteadOfZero() {
        JudgeContext ctx = buildContext(ContestConstant.TYPE_OI, List.of("3", "7"), List.of("3", "7"), null);
        JudgeInfo result = strategy.doJudge(ctx);
        assertEquals(JudgeInfoMessageEnum.ACCEPTED.getValue(), result.getMessage());
        assertEquals(ContestConstant.FULL_SCORE, result.getScore());
    }

    @Test
    void ioiPartialPassScoresProportionally() {
        JudgeContext ctx = buildContext(ContestConstant.TYPE_IOI, List.of("3", "7", "9", "11"), List.of("3", "7", "0", "0"), null);
        JudgeInfo result = strategy.doJudge(ctx);
        assertEquals(JudgeInfoMessageEnum.WRONG_ANSWER.getValue(), result.getMessage());
        assertEquals(50, result.getScore());
    }

    @Test
    void acmPassIsFullScoreAndWrongAnswerIsZero() {
        JudgeInfo ac = strategy.doJudge(buildContext(ContestConstant.TYPE_ACM, List.of("3"), List.of("3"), null));
        assertEquals(ContestConstant.FULL_SCORE, ac.getScore());

        JudgeInfo wa = strategy.doJudge(buildContext(ContestConstant.TYPE_ACM, List.of("3"), List.of("4"), null));
        assertEquals(0, wa.getScore());
    }

    @Test
    void systemErrorMapsToFailedStatusNotJudging() {
        ContestJudgeServiceImpl service = new ContestJudgeServiceImpl();

        JudgeInfo sysErr = new JudgeInfo();
        sysErr.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
        Integer status = ReflectionTestUtils.invokeMethod(service, "determineSubmissionStatus", sysErr);
        assertEquals(3, status, "SYSTEM_ERROR must transition to FAILED (3), not stay stuck in JUDGING (1)");

        JudgeInfo ole = new JudgeInfo();
        ole.setMessage(JudgeInfoMessageEnum.OUTPUT_LIMIT_EXCEEDED.getValue());
        Integer oleStatus = ReflectionTestUtils.invokeMethod(service, "determineSubmissionStatus", ole);
        assertEquals(3, oleStatus);

        JudgeInfo pending = new JudgeInfo();
        pending.setMessage(JudgeInfoMessageEnum.PENDING.getValue());
        Integer pendingStatus = ReflectionTestUtils.invokeMethod(service, "determineSubmissionStatus", pending);
        assertEquals(1, pendingStatus);

        JudgeInfo accepted = new JudgeInfo();
        accepted.setMessage(JudgeInfoMessageEnum.ACCEPTED.getValue());
        Integer acceptedStatus = ReflectionTestUtils.invokeMethod(service, "determineSubmissionStatus", accepted);
        assertEquals(2, acceptedStatus);
    }
    @Test void customContestFullScoreAppliesToAcceptedAndPartialJudgments() {
        JudgeContext accepted = buildContext(ContestConstant.TYPE_OI, List.of("3"), List.of("3"), null);
        accepted.setContestFullScore(200);
        assertEquals(200,strategy.doJudge(accepted).getScore());
        JudgeContext partial = buildContext(ContestConstant.TYPE_IOI, List.of("3","7"), List.of("3","0"), null);
        partial.setContestFullScore(50);
        assertEquals(25,strategy.doJudge(partial).getScore());
    }
    @Test void zeroPassTimeoutDoesNotAwardPoints() {
        JudgeContext ctx = buildContext(ContestConstant.TYPE_IOI, List.of("3"), List.of(), JudgeInfoMessageEnum.TIME_LIMIT_EXCEEDED.getValue());
        assertEquals(0,strategy.doJudge(ctx).getScore());
    }
}
