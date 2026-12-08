-- MySQL 8.4, one-time migration. Back up these three tables and stop judge writers first.
-- Do not run on a fresh install (create_table.sql already includes this schema).
ALTER TABLE question_submit ADD judgeLeaseOwner CHAR(36) NULL, ADD judgeLeaseUntil DATETIME(3) NULL;
ALTER TABLE contest_submission ADD judgeLeaseOwner CHAR(36) NULL, ADD judgeLeaseUntil DATETIME(3) NULL;

-- Keep the oldest active row per user/question. Preserve other rows as deleted history.
UPDATE question_solve redundant
JOIN question_solve earlier ON earlier.userId = redundant.userId
    AND earlier.questionId = redundant.questionId AND earlier.isDelete = 0 AND earlier.id < redundant.id
SET redundant.isDelete = 1 WHERE redundant.isDelete = 0;
ALTER TABLE question_solve
    ADD activeSolve TINYINT GENERATED ALWAYS AS (IF(isDelete = 0, 1, NULL)) STORED,
    ADD UNIQUE KEY uq_solve_active (userId, questionId, activeSolve);

-- Resume consumers on the new binary only. Pre-migration RUNNING rows with a queued
-- delivery are reclaimable immediately (NULL lease). Inspect any orphan with no
-- broker delivery and republish its existing ID via the maintenance rejudge workflow.
