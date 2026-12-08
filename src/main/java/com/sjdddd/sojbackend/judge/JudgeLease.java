package com.sjdddd.sojbackend.judge;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.util.UUID;

/** The broker's execution deadline plus a grace period, measured on the database clock. */
public record JudgeLease(String owner, long seconds) {
    public static final ScopedValue<Integer> TIMEOUT_SECONDS = ScopedValue.newInstance();

    public static JudgeLease newAttempt() {
        return new JudgeLease(UUID.randomUUID().toString(), 30L + TIMEOUT_SECONDS.orElse(300));
    }

    public <T> LambdaUpdateWrapper<T> claim(LambdaUpdateWrapper<T> row) {
        return row.apply("(status = 0 OR (status = 1 AND (judgeLeaseUntil IS NULL OR judgeLeaseUntil <= CURRENT_TIMESTAMP(3))))")
                .setSql("status={0},judgeLeaseOwner={1},judgeLeaseUntil=TIMESTAMPADD(SECOND,{2},CURRENT_TIMESTAMP(3))", 1, owner, seconds);
    }

    public <T> LambdaUpdateWrapper<T> finish(LambdaUpdateWrapper<T> row) {
        return row.apply("status = 1 AND judgeLeaseOwner = {0}", owner)
                .setSql("judgeLeaseOwner=NULL,judgeLeaseUntil=NULL");
    }

    public static RuntimeException missedClaim(Integer status) {
        return status != null && (status == 0 || status == 1) ? new RetryDelivery() : new DuplicateJudgeException();
    }

    /** Another worker owns this delivery, or it returned to WAITING during the claim. */
    public static final class RetryDelivery extends RuntimeException {}
}
