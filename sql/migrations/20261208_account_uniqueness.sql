-- Existing MySQL 8.x installations only. Back up and stop writes before applying.
-- Review the following groups if present; resolve ownership manually. The single
-- atomic ALTER fails on any duplicate and does not rewrite, merge or delete users.
SELECT userAccount, COUNT(*) AS active_count FROM user WHERE isDelete = 0
GROUP BY userAccount HAVING COUNT(*) > 1;
SELECT LOWER(TRIM(email)) AS normalized_email, COUNT(*) AS active_count FROM user WHERE isDelete = 0
GROUP BY LOWER(TRIM(email)) HAVING COUNT(*) > 1;

ALTER TABLE user
  ADD COLUMN activeAccount varchar(256) GENERATED ALWAYS AS (IF(isDelete = 0, userAccount, NULL)) VIRTUAL,
  ADD COLUMN activeEmail varchar(256) GENERATED ALWAYS AS (IF(isDelete = 0, LOWER(TRIM(email)), NULL)) VIRTUAL,
  ADD UNIQUE KEY uq_user_active_account (activeAccount),
  ADD UNIQUE KEY uq_user_active_email (activeEmail);
