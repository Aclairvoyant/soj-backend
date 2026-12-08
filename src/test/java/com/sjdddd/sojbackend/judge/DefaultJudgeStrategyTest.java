package com.sjdddd.sojbackend.judge;

import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.judge.strategy.DefaultJudgeStrategy;
import com.sjdddd.sojbackend.judge.strategy.JavaJudgeStrategy;
import com.sjdddd.sojbackend.judge.strategy.JudgeContext;
import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultJudgeStrategyTest {

    private JudgeContext buildContext(Long time, Long memory, String judgeConfig, List<String> expected, List<String> actual) {
        Question q = new Question();
        q.setId(1L);
        q.setJudgeConfig(judgeConfig);

        JudgeInfo sandbox = new JudgeInfo();
        sandbox.setTime(time);
        sandbox.setMemory(memory);

        List<JudgeCase> cases = expected.stream().map(out -> {
            JudgeCase jc = new JudgeCase();
            jc.setInput("in");
            jc.setOutput(out);
            return jc;
        }).toList();

        JudgeContext ctx = new JudgeContext();
        ctx.setQuestion(q);
        ctx.setJudgeInfo(sandbox);
        ctx.setJudgeCaseList(cases);
        ctx.setInputList(expected.stream().map(x -> "in").toList());
        ctx.setOutputList(actual);
        return ctx;
    }

    @Test
    void missingCasesAreConfigurationErrorsButEmptyStdinAndStdoutAreValid() {
        var empty = buildContext(0L, 0L, null, List.of(), List.of());
        var result = new DefaultJudgeStrategy().doJudge(empty);
        assertEquals(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue(), result.getMessage());
        assertEquals(0, result.getScore());
        var service = new com.sjdddd.sojbackend.service.impl.QuestionServiceImpl();
        var q = new Question();
        q.setTitle("test"); q.setTags("[]"); q.setContent("statement");
        for (String invalid : new String[]{null, "", "[]", "[null]", "[{}]", "[{\"input\":\"\"}]"}) {
            q.setJudgeCase(invalid);
            assertThrows(com.sjdddd.sojbackend.exception.BusinessException.class, () -> service.validQuestion(q, true));
        }
        q.setJudgeCase("[{\"input\":\"\",\"output\":\"\"}]");
        assertDoesNotThrow(() -> service.validQuestion(q, true));
        var mismatch = buildContext(0L, 0L, null, List.of("expected"), List.of("different"));
        mismatch.getJudgeInfo().setMessage(JudgeInfoMessageEnum.ACCEPTED.getValue());
        assertEquals(JudgeInfoMessageEnum.WRONG_ANSWER.getValue(), new DefaultJudgeStrategy().doJudge(mismatch).getMessage());
    }

    @Test
    void handlesNullMetricsAndTrailingWhitespaceCleanly() {
        DefaultJudgeStrategy strategy = new DefaultJudgeStrategy();
        JudgeContext ctx = buildContext(null, null, "{\"timeLimit\":1000,\"memoryLimit\":65536}", List.of("42"), List.of("42\r\n"));
        JudgeInfo res = strategy.doJudge(ctx);
        assertEquals(JudgeInfoMessageEnum.ACCEPTED.getValue(), res.getMessage());
        assertEquals(100, res.getScore());
    }

    @Test
    void detectsTimeAndMemoryLimitsAccurately() {
        DefaultJudgeStrategy strategy = new DefaultJudgeStrategy();
        JudgeInfo tle = strategy.doJudge(buildContext(1500L, 100L, "{\"timeLimit\":1000,\"memoryLimit\":65536}", List.of("1"), List.of("1")));
        assertEquals(JudgeInfoMessageEnum.TIME_LIMIT_EXCEEDED.getValue(), tle.getMessage());

        JudgeInfo mle = strategy.doJudge(buildContext(100L, 100000L, "{\"timeLimit\":1000,\"memoryLimit\":65536}", List.of("1"), List.of("1")));
        assertEquals(JudgeInfoMessageEnum.MEMORY_LIMIT_EXCEEDED.getValue(), mle.getMessage());
    }

    @Test
    void javaStrategyNoLongerSubtractsTenSeconds() {
        JavaJudgeStrategy javaStrategy = new JavaJudgeStrategy();
        // 5000ms against a 1000ms limit MUST trigger TLE (previously 5000 - 10000 <= 1000 falsely passed!)
        JudgeInfo res = javaStrategy.doJudge(buildContext(5000L, 100L, "{\"timeLimit\":1000,\"memoryLimit\":65536}", List.of("1"), List.of("1")));
        assertEquals(JudgeInfoMessageEnum.TIME_LIMIT_EXCEEDED.getValue(), res.getMessage());

        // 1300ms against a 1000ms limit passes with 500ms JVM startup allowance
        JudgeInfo allowed = javaStrategy.doJudge(buildContext(1300L, 100L, "{\"timeLimit\":1000,\"memoryLimit\":65536}", List.of("1"), List.of("1")));
        assertEquals(JudgeInfoMessageEnum.ACCEPTED.getValue(), allowed.getMessage());
    }
}
