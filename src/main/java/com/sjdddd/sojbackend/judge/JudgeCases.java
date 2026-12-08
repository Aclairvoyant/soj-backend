package com.sjdddd.sojbackend.judge;

import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import java.util.List;

public final class JudgeCases {
    private JudgeCases() {}

    public static boolean valid(List<JudgeCase> cases) {
        return cases != null && !cases.isEmpty() && cases.stream().allMatch(
                c -> c != null && c.getInput() != null && c.getOutput() != null);
    }

    public static List<JudgeCase> parse(String json, ErrorCode error) {
        if (json != null && JSONUtil.isTypeJSONArray(json)) {
            try {
                List<JudgeCase> cases = JSONUtil.toList(json, JudgeCase.class);
                if (valid(cases)) return cases;
            } catch (RuntimeException ignored) {
                // Keep malformed configuration out of both publishing and execution.
            }
        }
        throw new BusinessException(error, "至少需要一个包含输入和预期输出的有效测试用例");
    }
}
