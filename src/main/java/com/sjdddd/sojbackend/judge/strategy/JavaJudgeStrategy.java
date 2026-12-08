package com.sjdddd.sojbackend.judge.strategy;

/**
 * Java 判题策略
 * 继承 DefaultJudgeStrategy 消除重复代码，仅给予合理的 JVM 启动缓冲（默认 500ms）
 */
public class JavaJudgeStrategy extends DefaultJudgeStrategy {

    private static final long JVM_STARTUP_ALLOWANCE_MS = 500L;

    @Override
    protected long getExtraTimeAllowanceMs() {
        return JVM_STARTUP_ALLOWANCE_MS;
    }
}
