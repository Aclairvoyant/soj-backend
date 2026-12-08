-- MySQL 8.0+. Run against the selected SOJ schema after taking a database backup.
-- No table is dropped and no row is physically deleted. Run before deploying the new application.
DROP PROCEDURE IF EXISTS migrate_contest_20261203;
DELIMITER $$
CREATE PROCEDURE migrate_contest_20261203()
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contest' AND column_name='revealStatus') THEN
        ALTER TABLE contest ADD COLUMN revealStatus INT NOT NULL DEFAULT 0 COMMENT '0普通 1待揭榜 2滚榜中 3已揭榜';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contest' AND column_name='revealedUserIds') THEN
        ALTER TABLE contest ADD COLUMN revealedUserIds TEXT NULL;
    END IF;
    -- Ongoing/new contests retain their frozen view even across a scheduler restart.
    UPDATE contest SET revealStatus=1 WHERE type=1 AND isDelete=0 AND revealStatus=0
        AND (status IN (0,1) OR endTime>NOW());
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contest' AND column_name='ratingSettled') THEN
        ALTER TABLE contest ADD COLUMN ratingSettled INT NOT NULL DEFAULT 0;
        -- Already published ratings remain settled until an explicit chronological recalculation.
        UPDATE contest c SET ratingSettled=1 WHERE c.status=2 AND EXISTS(SELECT 1 FROM contest_rating r WHERE r.contestId=c.id AND r.isDelete=0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contest_virtual_participation' AND column_name='duration') THEN
        ALTER TABLE contest_virtual_participation ADD COLUMN duration INT NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contest_virtual_participation' AND column_name='endTime') THEN
        ALTER TABLE contest_virtual_participation ADD COLUMN endTime DATETIME NULL;
    END IF;
    UPDATE contest_virtual_participation v JOIN contest c ON v.contestId=c.id
    SET v.duration=TIMESTAMPDIFF(MINUTE,c.startTime,c.endTime) WHERE v.duration IS NULL OR v.duration<=0;
    UPDATE contest_virtual_participation SET endTime=DATE_ADD(startTime,INTERVAL duration MINUTE) WHERE endTime IS NULL;

    -- Keep the earliest approved active registration; retain duplicates as soft-deleted history.
    UPDATE contest_registration r JOIN (
        SELECT id, ROW_NUMBER() OVER(PARTITION BY contestId,userId ORDER BY (status=1) DESC,createTime,id) AS position
        FROM contest_registration WHERE isDelete=0
    ) duplicates ON duplicates.id=r.id SET r.isDelete=1 WHERE duplicates.position>1;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contest_registration' AND column_name='activeUserId') THEN
        ALTER TABLE contest_registration ADD COLUMN activeUserId BIGINT UNSIGNED GENERATED ALWAYS AS (IF(isDelete=0,userId,NULL)) STORED;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='contest_registration' AND index_name='uniq_active_registration') THEN
        ALTER TABLE contest_registration ADD UNIQUE KEY uniq_active_registration(contestId,activeUserId);
    END IF;
    UPDATE contest_virtual_participation v JOIN (
        SELECT id, ROW_NUMBER() OVER(PARTITION BY contestId,userId ORDER BY startTime,id) AS position
        FROM contest_virtual_participation WHERE isDelete=0
    ) duplicates ON duplicates.id=v.id SET v.isDelete=1 WHERE duplicates.position>1;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contest_virtual_participation' AND column_name='activeUserId') THEN
        ALTER TABLE contest_virtual_participation ADD COLUMN activeUserId BIGINT UNSIGNED GENERATED ALWAYS AS (IF(isDelete=0,userId,NULL)) STORED;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='contest_virtual_participation' AND index_name='uniq_active_virtual') THEN
        ALTER TABLE contest_virtual_participation ADD UNIQUE KEY uniq_active_virtual(contestId,activeUserId);
    END IF;
END$$
CALL migrate_contest_20261203()$$
DROP PROCEDURE migrate_contest_20261203$$
DELIMITER ;
