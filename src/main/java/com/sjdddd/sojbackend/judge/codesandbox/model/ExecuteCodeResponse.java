package com.sjdddd.sojbackend.judge.codesandbox.model;

import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;

/**
 * 代码沙箱执行响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteCodeResponse {
    /**
     * 一组输出
     */
    private List<String> outputList;

    /**
     * 接口信息
     */
    private String message;

    /**
     * 判题状态
     */
    private Integer status;

    /**
     * 判题详情
     */
    private JudgeInfo judgeInfo;

    /**
     * 创建统一的系统错误响应，便于分布式调度与降级识别故障转移
     */
    public static ExecuteCodeResponse systemError(String message) {
        JudgeInfo errorJudgeInfo = new JudgeInfo();
        errorJudgeInfo.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
        errorJudgeInfo.setTime(0L);
        errorJudgeInfo.setMemory(0L);

        return ExecuteCodeResponse.builder()
                .message(message)
                .status(3)
                .outputList(Collections.emptyList())
                .judgeInfo(errorJudgeInfo)
                .build();
    }

    /**
     * 判断是否为需要故障转移/降级的系统级错误
     */
    public boolean isSystemError() {
        if (judgeInfo == null || judgeInfo.getMessage() == null) {
            return false;
        }
        String msg = judgeInfo.getMessage();
        return JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(msg)
                || "SYSTEM_ERROR".equalsIgnoreCase(msg);
    }
}
