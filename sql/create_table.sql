# 数据库初始化

-- 创建库


-- 切换库


-- 用户表
create table if not exists user
(
    id           bigint auto_increment comment 'id' primary key,
    userAccount  varchar(256)                           not null comment '账号',
    userPassword varchar(512)                           not null comment '密码',
    email        varchar(256)                           not null comment '邮箱',
    unionId      varchar(256)                           null comment '微信开放平台id',
    mpOpenId     varchar(256)                           null comment '公众号openId',
    userName     varchar(256)                           null comment '用户昵称',
    userAvatar   varchar(1024)                          null comment '用户头像',
    userProfile  varchar(512)                           null comment '用户简介',
    userRole     varchar(256) default 'user'            not null comment '用户角色：user/admin/ban',
    createTime   datetime     default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime   datetime     default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete     tinyint      default 0                 not null comment '是否删除',
    lastLoginTime DATETIME DEFAULT NULL COMMENT '最后登录时间',
    activeAccount varchar(256) generated always as (if(isDelete = 0, userAccount, NULL)) virtual,
    activeEmail varchar(256) generated always as (if(isDelete = 0, lower(trim(email)), NULL)) virtual,
    unique key uq_user_active_account (activeAccount),
    unique key uq_user_active_email (activeEmail),
    index idx_unionId (unionId)
) comment '用户' collate = utf8mb4_unicode_ci;

-- 题目表
create table if not exists question
(
    id          bigint auto_increment comment 'id' primary key,
    title       varchar(512)                       null comment '标题',
    content     text                               null comment '内容',
    tags        varchar(1024)                      null comment '标签列表（json 数组）',
    answer      text                               null comment '题目答案',
    submitNum   int      default 0                 not null comment '题目提交数',
    acceptedNum int      default 0                 not null comment '题目通过数',
    judgeCase   text                               null comment '判题用例（json 数组）',
    judgeConfig text                               null comment '判题配置（json 对象）',
    thumbNum    int      default 0                 not null comment '点赞数',
    favourNum   int      default 0                 not null comment '收藏数',
    isPublic    tinyint  default 1                 not null comment '是否公开：0-私有，1-公开',
    source      varchar(256)                       null comment '题目来源',
    contestOnly tinyint  default 0                 not null comment '是否仅限比赛：0-否，1-是',
    userId      bigint                             not null comment '创建用户 id',
    createTime  datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime  datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete    tinyint  default 0                 not null comment '是否删除',
    index idx_userId (userId),
    index idx_isPublic (isPublic),
    index idx_contestOnly (contestOnly)
) comment '题目' collate = utf8mb4_unicode_ci;

-- 题目提交表
create table if not exists question_submit
(
    id         bigint auto_increment comment 'id' primary key,
    language   varchar(128)                       not null comment '编程语言',
    code       text                               not null comment '用户代码',
    judgeInfo  text                               null comment '判题信息（json 对象）',
    judgeLeaseOwner char(36) null,
    judgeLeaseUntil datetime(3) null,
    status     int      default 0                 not null comment '判题状态（0 - 待判题、1 - 判题中、2 - 成功、3 - 失败）',
    questionId bigint                             not null comment '题目 id',
    userId     bigint                             not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete   tinyint  default 0                 not null comment '是否删除',
    index idx_questionId (questionId),
    index idx_userId (userId)
) COLLATE = utf8mb4_unicode_ci comment '题目提交';


-- 用户已经解决题目数
DROP TABLE IF EXISTS `question_solve`;
CREATE TABLE `question_solve`
(
    `id`         bigint                                                         NOT NULL COMMENT 'id',
    `userId`     bigint                                                         NOT NULL COMMENT '用户id',
    `questionId` bigint                                                         NOT NULL COMMENT '题目id',
    `title`      varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci  NOT NULL COMMENT '题目标题',
    `tags`       varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '题目标签',
    `createTime` datetime                                                       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建日期',
    `updateTime` datetime                                                       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日期',
    `isDelete`   tinyint                                                        NOT NULL DEFAULT 0 COMMENT '是否删除',
    activeSolve tinyint GENERATED ALWAYS AS (IF(isDelete = 0, 1, NULL)) STORED,
    UNIQUE KEY uq_solve_active (userId, questionId, activeSolve),
    PRIMARY KEY (`id`) USING BTREE
) COLLATE = utf8mb4_unicode_ci COMMENT = '用户已经解决题目数';

-- 帖子表
create table if not exists post
(
    id         bigint auto_increment comment 'id' primary key,
    title      varchar(512)                       null comment '标题',
    content    text                               null comment '内容',
    picture    text                               null comment '图片列表（json 数组）',
    tags       varchar(1024)                      null comment '标签列表（json 数组）',
    thumbNum   int      default 0                 not null comment '点赞数',
    favourNum  int      default 0                 not null comment '收藏数',
    userId     bigint                             not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete   tinyint  default 0                 not null comment '是否删除',
    index idx_userId (userId)
) comment '帖子' collate = utf8mb4_unicode_ci;

-- 帖子点赞表（硬删除）
create table if not exists post_thumb
(
    id         bigint auto_increment comment 'id' primary key,
    postId     bigint                             not null comment '帖子 id',
    userId     bigint                             not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    index idx_postId (postId),
    index idx_userId (userId)
) comment '帖子点赞';

-- 帖子收藏表（硬删除）
create table if not exists post_favour
(
    id         bigint auto_increment comment 'id' primary key,
    postId     bigint                             not null comment '帖子 id',
    userId     bigint                             not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    index idx_postId (postId),
    index idx_userId (userId)
) comment '帖子收藏';

-- 帖子评论表
CREATE TABLE if not exists post_comment
(
    id         bigint                             NOT NULL AUTO_INCREMENT COMMENT 'id',
    postId     bigint                             NOT NULL COMMENT '帖子 id',
    userId     bigint                             NOT NULL COMMENT '创建用户 id',
    parentId   bigint   DEFAULT NULL COMMENT '父评论 id，如果是顶级评论则为NULL',
    content    text                               NOT NULL COMMENT '评论内容',
    createTime datetime DEFAULT CURRENT_TIMESTAMP NOT NULL COMMENT '创建时间',
    updateTime datetime DEFAULT CURRENT_TIMESTAMP NOT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    isDelete   tinyint                            NOT NULL DEFAULT '0' COMMENT '是否删除',
    PRIMARY KEY (id),
    index idx_postId (postId),
    index idx_parentId (parentId)
) COLLATE = utf8mb4_unicode_ci COMMENT ='帖子评论';


-- 公告表
create table if not exists announcement
(
    id         bigint auto_increment comment 'id' primary key,
    title      varchar(512)                       not null comment '公告标题',
    content    text                               not null comment '公告内容',
    userId     bigint                             not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    status     int      default 0                 not null comment '公告状态（0 - 可见、1 - 隐藏）',
    isDelete   tinyint  default 0                 not null comment '是否删除',
    index idx_userId (userId),
    index idx_announcementId (id)
) COLLATE = utf8mb4_unicode_ci comment '公告';


-- 题目评论表
CREATE TABLE IF NOT EXISTS question_comment
(
    id         BIGINT AUTO_INCREMENT COMMENT 'id' PRIMARY KEY,
    questionId BIGINT                             NOT NULL COMMENT '题目 id',
    userId     BIGINT                             NOT NULL COMMENT '创建用户 id',
    content    TEXT                               NOT NULL COMMENT '评论内容',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP NOT NULL COMMENT '创建时间',
    updateTime DATETIME DEFAULT CURRENT_TIMESTAMP NOT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    isDelete   TINYINT  DEFAULT 0                 NOT NULL COMMENT '是否删除',
    INDEX idx_postId (questionId),
    INDEX idx_userId (userId)
) COMMENT '题目评论' COLLATE = utf8mb4_unicode_ci;

-- 题单表
DROP TABLE IF EXISTS `problem_set`;
CREATE TABLE `problem_set`
(
    `id`          bigint                                                         NOT NULL AUTO_INCREMENT COMMENT '题单id',
    `name`        varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci  NOT NULL COMMENT '题单名称',
    `description` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL     DEFAULT NULL COMMENT '题单描述',
    `isPublic`    tinyint                                                        NOT NULL DEFAULT 1 COMMENT '是否公开 0-私有 1-公开',
    `isOfficial`  tinyint                                                        NOT NULL DEFAULT 0 COMMENT '是否官方题单 0-用户题单 1-官方题单',
    `userId`      bigint                                                         NOT NULL COMMENT '创建者id',
    `createTime`  datetime                                                       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`  datetime                                                       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`    tinyint                                                        NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`) USING BTREE,
    INDEX `idx_user_id` (`userId` ASC) USING BTREE,
    INDEX `idx_is_public` (`isPublic` ASC) USING BTREE,
    INDEX `idx_is_official` (`isOfficial` ASC) USING BTREE
) ENGINE = InnoDB
  AUTO_INCREMENT = 1938571584115912707
  CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '题单'
  ROW_FORMAT = Dynamic;

-- 题单-题目关联表
DROP TABLE IF EXISTS `problem_set_question`;
CREATE TABLE `problem_set_question`
(
    `id`           bigint   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `problemSetId` bigint   NOT NULL COMMENT '题单id',
    `questionId`   bigint   NOT NULL COMMENT '题目id',
    `sortOrder`    int      NOT NULL DEFAULT 0 COMMENT '题目排序',
    `createTime`   datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`   datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`     tinyint  NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`) USING BTREE,
    INDEX `idx_question_set_id` (`problemSetId` ASC) USING BTREE,
    INDEX `idx_question_id` (`questionId` ASC) USING BTREE
) ENGINE = InnoDB
  CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '题单-题目关联'
  ROW_FORMAT = Dynamic;

-- 用户每日打卡表
CREATE TABLE IF NOT EXISTS user_checkin (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    userId BIGINT NOT NULL COMMENT '用户ID',
    checkinDate DATE NOT NULL COMMENT '打卡日期',
    createTime DATETIME DEFAULT CURRENT_TIMESTAMP NOT NULL COMMENT '创建时间',
    UNIQUE KEY uniq_user_date (userId, checkinDate),
    INDEX idx_user_id (userId)
) COMMENT='用户每日打卡表' COLLATE = utf8mb4_unicode_ci;

-- 管理员通知表
DROP TABLE IF EXISTS `admin_sys_notice`;
CREATE TABLE `admin_sys_notice`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `title`       VARCHAR(255)             DEFAULT NULL COMMENT '标题',
    `content`     TEXT COMMENT '内容',
    `type`        VARCHAR(64)              DEFAULT NULL COMMENT '指定发送用户类型',
    `state`       TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已拉取给用户 0-未拉取 1-已拉取',
    `recipientId` BIGINT UNSIGNED          DEFAULT NULL COMMENT '接收通知的用户ID',
    `adminId`     BIGINT UNSIGNED          DEFAULT NULL COMMENT '发送通知的管理员ID',
    `createTime`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`    TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    `problemSetId` BIGINT DEFAULT NULL COMMENT '关联题单id',
    PRIMARY KEY (`id`),
    KEY `idx_recipientId` (`recipientId`),
    KEY `idx_adminId` (`adminId`),
    KEY `idx_state` (`state`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='管理员通知表';

-- 消息提醒表
DROP TABLE IF EXISTS `msg_remind`;
CREATE TABLE `msg_remind`
(
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `action`        VARCHAR(64)     NOT NULL COMMENT '动作类型，如Like_Post、Like_Discuss、Discuss、Reply等',
    `sourceId`      BIGINT UNSIGNED          DEFAULT NULL COMMENT '消息来源ID，讨论ID或比赛ID',
    `sourceType`    VARCHAR(64)              DEFAULT NULL COMMENT '事件源类型：Discussion、Contest等',
    `sourceContent` VARCHAR(255)             DEFAULT NULL COMMENT '事件源内容，如回复内容、评论标题等',
    `quoteId`       BIGINT UNSIGNED          DEFAULT NULL COMMENT '引用上一级评论或回复ID',
    `quoteType`     VARCHAR(64)              DEFAULT NULL COMMENT '引用上一级类型：Comment、Reply',
    `url`           VARCHAR(255)             DEFAULT NULL COMMENT '事件发生地点链接',
    `state`         TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已读 0-未读 1-已读',
    `senderId`      BIGINT UNSIGNED          DEFAULT NULL COMMENT '操作者ID',
    `recipientId`   BIGINT UNSIGNED          DEFAULT NULL COMMENT '接收用户ID',
    `createTime`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`      TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    KEY `idx_recipientId` (`recipientId`),
    KEY `idx_senderId` (`senderId`),
    KEY `idx_state` (`state`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='消息提醒表';

-- 用户系统通知表
DROP TABLE IF EXISTS `user_sys_notice`;
CREATE TABLE `user_sys_notice`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `noticeId`    BIGINT UNSIGNED          DEFAULT NULL COMMENT '系统通知ID',
    `recipientId` BIGINT UNSIGNED          DEFAULT NULL COMMENT '接收通知的用户ID',
    `type`        VARCHAR(32)              DEFAULT NULL COMMENT '消息类型，sys-系统通知，mine-我的信息',
    `state`       TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已读 0-未读 1-已读',
    `createTime`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`    TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    KEY `idx_noticeId` (`noticeId`),
    KEY `idx_recipientId` (`recipientId`),
    KEY `idx_state` (`state`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户系统通知表';

-- 比赛表
DROP TABLE IF EXISTS `contest`;
CREATE TABLE `contest`
(
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '比赛ID',
    `title`       VARCHAR(255)    NOT NULL COMMENT '比赛标题',
    `description` TEXT COMMENT '比赛描述',
    `type`        INT             NOT NULL COMMENT '比赛类型：1-ACM, 2-OI, 3-IOI',
    `status`      INT             NOT NULL DEFAULT 0 COMMENT '比赛状态：0-等待开始, 1-进行中, 2-已结束',
    `startTime`   DATETIME        NOT NULL COMMENT '开始时间',
    `endTime`     DATETIME        NOT NULL COMMENT '结束时间',
    `registerStartTime` DATETIME  DEFAULT NULL COMMENT '报名开始时间',
    `registerEndTime`   DATETIME  DEFAULT NULL COMMENT '报名结束时间',
    `duration`    INT             NOT NULL COMMENT '比赛时长(分钟)',
    `maxParticipants` INT         DEFAULT NULL COMMENT '最大参赛人数',
    `penaltyTime` INT             DEFAULT NULL COMMENT '罚时时间（ACM赛制，分钟）',
    `allowVirtual` TINYINT        NOT NULL DEFAULT 0 COMMENT '是否允许虚拟参赛 0-否 1-是',
    `virtualStartTime` DATETIME   DEFAULT NULL COMMENT '虚拟参赛开始时间',
    `virtualEndTime`   DATETIME   DEFAULT NULL COMMENT '虚拟参赛结束时间',
    `password`    VARCHAR(255)    DEFAULT NULL COMMENT '比赛密码',
    `isPublic`    TINYINT         NOT NULL DEFAULT 1 COMMENT '是否公开 0-私有 1-公开',
    `creatorId`   BIGINT UNSIGNED NOT NULL COMMENT '创建者ID',
    `createTime`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`    TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    `revealStatus` INT NOT NULL DEFAULT 0 COMMENT '0普通 1待揭榜 2滚榜中 3已揭榜',
    `revealedUserIds` TEXT NULL,
    `ratingSettled` INT NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_creatorId` (`creatorId`),
    KEY `idx_status` (`status`),
    KEY `idx_type` (`type`),
    KEY `idx_startTime` (`startTime`),
    KEY `idx_endTime` (`endTime`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='比赛表';

-- 比赛题目关联表
DROP TABLE IF EXISTS `contest_question`;
CREATE TABLE `contest_question`
(
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contestId`  BIGINT UNSIGNED NOT NULL COMMENT '比赛ID',
    `questionId` BIGINT UNSIGNED NOT NULL COMMENT '题目ID',
    `sortOrder`  INT             NOT NULL DEFAULT 0 COMMENT '题目排序',
    `score`      INT             NOT NULL DEFAULT 100 COMMENT '题目分值',
    `createTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`   TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    KEY `idx_contestId` (`contestId`),
    KEY `idx_questionId` (`questionId`),
    UNIQUE KEY `uniq_contest_question` (`contestId`, `questionId`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='比赛题目关联表';

-- 比赛报名表
DROP TABLE IF EXISTS `contest_registration`;
CREATE TABLE `contest_registration`
(
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contestId`  BIGINT UNSIGNED NOT NULL COMMENT '比赛ID',
    `userId`     BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `status`     INT             NOT NULL DEFAULT 0 COMMENT '报名状态：0-待审核, 1-已通过, 2-已拒绝',
    `createTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`   TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    `activeUserId` BIGINT UNSIGNED GENERATED ALWAYS AS (IF(isDelete=0,userId,NULL)) STORED,
    UNIQUE KEY `uniq_active_registration` (`contestId`,`activeUserId`),
    PRIMARY KEY (`id`),
    KEY `idx_contestId` (`contestId`),
    KEY `idx_userId` (`userId`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='比赛报名表';

-- 比赛虚拟参赛表
DROP TABLE IF EXISTS `contest_virtual_participation`;
CREATE TABLE `contest_virtual_participation`
(
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contestId`  BIGINT UNSIGNED NOT NULL COMMENT '比赛ID',
    `userId`     BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `startTime`  DATETIME        NOT NULL COMMENT '虚拟参赛开始时间',
    `endTime` DATETIME NULL COMMENT '虚拟参赛实际结束时间',
    `duration`   INT             NOT NULL COMMENT '虚拟参赛时长(分钟)',
    `status`     INT             NOT NULL DEFAULT 0 COMMENT '虚拟参赛状态：0-等待开始, 1-进行中, 2-已结束',
    `isRated`    INT             NOT NULL DEFAULT 0 COMMENT '是否计入积分：0-不计入，1-计入',
    `createTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`   TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    `activeUserId` BIGINT UNSIGNED GENERATED ALWAYS AS (IF(isDelete=0,userId,NULL)) STORED,
    UNIQUE KEY `uniq_active_virtual` (`contestId`,`activeUserId`),
    PRIMARY KEY (`id`),
    KEY `idx_contestId` (`contestId`),
    KEY `idx_userId` (`userId`),
    KEY `idx_status` (`status`),
    KEY `idx_startTime` (`startTime`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='比赛虚拟参赛表';

-- 比赛提交表
DROP TABLE IF EXISTS `contest_submission`;
CREATE TABLE `contest_submission`
(
    `id`                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contestId`               BIGINT UNSIGNED NOT NULL COMMENT '比赛ID',
    `userId`                  BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `questionId`              BIGINT UNSIGNED NOT NULL COMMENT '题目ID',
    `submitTime`              DATETIME        NOT NULL COMMENT '提交时间',
    `language`                VARCHAR(128)    NOT NULL COMMENT '编程语言',
    `code`                    TEXT            NOT NULL COMMENT '代码',
    `status`                  INT             NOT NULL DEFAULT 0 COMMENT '判题状态',
    `judgeInfo`               TEXT COMMENT '判题信息',
    judgeLeaseOwner char(36) null,
    judgeLeaseUntil datetime(3) null,
    `score`                   INT             NOT NULL DEFAULT 0 COMMENT '得分',
    `isVirtual`               TINYINT         NOT NULL DEFAULT 0 COMMENT '是否虚拟参赛 0-否 1-是',
    `virtualParticipationId`  BIGINT UNSIGNED DEFAULT NULL COMMENT '虚拟参赛ID',
    `createTime`              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`                TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    KEY `idx_contestId` (`contestId`),
    KEY `idx_userId` (`userId`),
    KEY `idx_questionId` (`questionId`),
    KEY `idx_virtualParticipationId` (`virtualParticipationId`),
    KEY `idx_submitTime` (`submitTime`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='比赛提交表';

-- 比赛排名表
DROP TABLE IF EXISTS `contest_ranking`;
CREATE TABLE `contest_ranking`
(
    `id`                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contestId`              BIGINT UNSIGNED NOT NULL COMMENT '比赛ID',
    `userId`                 BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `rank`                   INT             NOT NULL DEFAULT 0 COMMENT '排名',
    `totalScore`             INT             NOT NULL DEFAULT 0 COMMENT '总分',
    `solvedCount`            INT             NOT NULL DEFAULT 0 COMMENT '解题数量',
    `totalTime`              INT             NOT NULL DEFAULT 0 COMMENT '总用时(分钟)',
    `problemScores`          TEXT COMMENT '各题得分详情(JSON)',
    `lastSubmitTime`         DATETIME        DEFAULT NULL COMMENT '最后提交时间',
    `isVirtual`              TINYINT         NOT NULL DEFAULT 0 COMMENT '是否虚拟参赛 0-否 1-是',
    `virtualParticipationId` BIGINT UNSIGNED DEFAULT NULL COMMENT '虚拟参赛ID',
    `createTime`             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`               TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    KEY `idx_contestId` (`contestId`),
    KEY `idx_userId` (`userId`),
    KEY `idx_rank` (`rank`),
    KEY `idx_totalScore` (`totalScore`),
    KEY `idx_virtualParticipationId` (`virtualParticipationId`),
    UNIQUE KEY `uniq_contest_user_virtual` (`contestId`, `userId`, `isVirtual`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='比赛排名表';

-- 比赛积分表
DROP TABLE IF EXISTS `contest_rating`;
CREATE TABLE `contest_rating`
(
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contestId`  BIGINT UNSIGNED NOT NULL COMMENT '比赛ID',
    `userId`     BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `oldRating`  INT             NOT NULL DEFAULT 1500 COMMENT '参赛前积分',
    `newRating`  INT             NOT NULL DEFAULT 1500 COMMENT '参赛后积分',
    `ratingChange` INT           NOT NULL DEFAULT 0 COMMENT '积分变化',
    `rank`       INT             NOT NULL DEFAULT 0 COMMENT '比赛排名',
    `performance` INT            NOT NULL DEFAULT 0 COMMENT '表现分',
    `createTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`   TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    KEY `idx_contestId` (`contestId`),
    KEY `idx_userId` (`userId`),
    KEY `idx_newRating` (`newRating`),
    UNIQUE KEY `uniq_contest_user` (`contestId`, `userId`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='比赛积分表';

-- 用户积分历史表
DROP TABLE IF EXISTS `user_rating_history`;
CREATE TABLE `user_rating_history`
(
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `userId`       BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `contestId`    BIGINT UNSIGNED DEFAULT NULL COMMENT '比赛ID',
    `oldRating`    INT             NOT NULL DEFAULT 1500 COMMENT '旧积分',
    `newRating`    INT             NOT NULL DEFAULT 1500 COMMENT '新积分',
    `ratingChange` INT             NOT NULL DEFAULT 0 COMMENT '积分变化',
    `reason`       VARCHAR(255)    DEFAULT NULL COMMENT '积分变化原因',
    `createTime`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`     TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    KEY `idx_userId` (`userId`),
    KEY `idx_contestId` (`contestId`),
    KEY `idx_createTime` (`createTime`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户积分历史表';

-- 用户积分表
DROP TABLE IF EXISTS `user_rating`;
CREATE TABLE `user_rating`
(
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `userId`           BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `currentRating`    INT             NOT NULL DEFAULT 1500 COMMENT '当前积分',
    `maxRating`        INT             NOT NULL DEFAULT 1500 COMMENT '历史最高积分',
    `contestCount`     INT             NOT NULL DEFAULT 0 COMMENT '参赛次数',
    `lastContestTime`  DATETIME        DEFAULT NULL COMMENT '最后参赛时间',
    `createTime`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updateTime`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `isDelete`         TINYINT         NOT NULL DEFAULT 0 COMMENT '是否删除 0-否 1-是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uniq_userId` (`userId`),
    KEY `idx_currentRating` (`currentRating`),
    KEY `idx_maxRating` (`maxRating`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户积分表';
