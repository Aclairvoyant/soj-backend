-- Read-only audit for B05/B18. Run on a consistent backup or read replica.
-- Missing submissions may have been archived. Review the rows before correcting any data.
WITH accepted AS (
  SELECT questionId, userId FROM question_submit WHERE isDelete = 0 AND status = 2
    AND JSON_UNQUOTE(JSON_EXTRACT(IF(JSON_VALID(judgeInfo), judgeInfo, '{}'), '$.message')) = 'Accepted'
  GROUP BY questionId, userId
)
SELECT s.id, s.questionId, s.userId FROM question_solve s
LEFT JOIN accepted a ON a.questionId = s.questionId AND a.userId = s.userId
WHERE s.isDelete = 0 AND a.userId IS NULL;

WITH accepted AS (
  SELECT questionId, COUNT(*) AS n FROM question_submit WHERE isDelete = 0 AND status = 2
    AND JSON_UNQUOTE(JSON_EXTRACT(IF(JSON_VALID(judgeInfo), judgeInfo, '{}'), '$.message')) = 'Accepted'
  GROUP BY questionId
)
SELECT q.id, q.acceptedNum AS storedAccepted, COALESCE(a.n, 0) AS recordedAccepted
FROM question q LEFT JOIN accepted a ON a.questionId = q.id
WHERE q.isDelete = 0 AND q.acceptedNum <> COALESCE(a.n, 0);
