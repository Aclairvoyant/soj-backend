-- 统一消息系统数据库表结构

-- 1. 统一消息表
CREATE TABLE unified_message
(
    id              BIGINT PRIMARY KEY COMMENT '主键ID',
    message_type    VARCHAR(50) NOT NULL COMMENT '消息类型',
    category        VARCHAR(20) NOT NULL COMMENT '消息分类',
    priority        TINYINT  DEFAULT 1 COMMENT '消息优先级 1:低 2:中 3:高 4:紧急',

    sender_id       BIGINT COMMENT '发送者ID',
    recipient_id    BIGINT      NOT NULL COMMENT '接收者ID',

    title           VARCHAR(200) COMMENT '消息标题',
    content         TEXT COMMENT '消息内容',
    template_id     BIGINT COMMENT '消息模板ID',
    template_data   JSON COMMENT '模板数据',

    source_type     VARCHAR(50) COMMENT '来源类型',
    source_id       BIGINT COMMENT '来源ID',
    url             VARCHAR(500) COMMENT '跳转链接',

    status          TINYINT  DEFAULT 0 COMMENT '消息状态 0:未读 1:已读 2:删除',
    is_realtime     TINYINT  DEFAULT 1 COMMENT '是否需要实时推送 0:否 1:是',

    aggregate_key   VARCHAR(100) COMMENT '消息聚合键',
    aggregate_count INT      DEFAULT 1 COMMENT '聚合数量',

    create_time     DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    read_time       DATETIME COMMENT '阅读时间',
    expire_time     DATETIME COMMENT '过期时间',
    update_time     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_delete       TINYINT  DEFAULT 0 COMMENT '是否删除 0-否 1-是',

    INDEX idx_recipient_status (recipient_id, status),
    INDEX idx_recipient_category (recipient_id, category),
    INDEX idx_type_category (message_type, category),
    INDEX idx_aggregate_key (aggregate_key),
    INDEX idx_create_time (create_time),
    INDEX idx_sender_id (sender_id),
    INDEX idx_source (source_type, source_id),
    INDEX idx_priority_realtime (priority, is_realtime)
) COMMENT '统一消息表';

-- 2. 消息模板表
CREATE TABLE message_template
(
    id               BIGINT PRIMARY KEY COMMENT '主键ID',
    template_code    VARCHAR(50) UNIQUE NOT NULL COMMENT '模板代码',
    message_type     VARCHAR(50)        NOT NULL COMMENT '消息类型',
    title_template   VARCHAR(200) COMMENT '标题模板',
    content_template TEXT COMMENT '内容模板',
    url_template     VARCHAR(500) COMMENT 'URL模板',
    is_active        TINYINT  DEFAULT 1 COMMENT '是否启用 0:禁用 1:启用',
    description      VARCHAR(500) COMMENT '模板描述',
    create_time      DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_delete        TINYINT  DEFAULT 0 COMMENT '是否删除 0-否 1-是',

    INDEX idx_template_code (template_code),
    INDEX idx_message_type (message_type),
    INDEX idx_is_active (is_active)
) COMMENT '消息模板表';

-- 3. 消息统计表
CREATE TABLE message_statistics
(
    id           BIGINT PRIMARY KEY COMMENT '主键ID',
    user_id      BIGINT COMMENT '用户ID（null表示系统统计）',
    message_type VARCHAR(50) COMMENT '消息类型',
    category     VARCHAR(20) COMMENT '消息分类',
    date_key     DATE NOT NULL COMMENT '统计日期',

    send_count   INT      DEFAULT 0 COMMENT '发送数量',
    read_count   INT      DEFAULT 0 COMMENT '阅读数量',
    delete_count INT      DEFAULT 0 COMMENT '删除数量',

    create_time  DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    UNIQUE KEY uk_user_type_date (user_id, message_type, date_key),
    INDEX idx_date_key (date_key),
    INDEX idx_user_id (user_id),
    INDEX idx_category (category)
) COMMENT '消息统计表';

-- 插入默认消息模板
INSERT INTO message_template (id, template_code, message_type, title_template, content_template, url_template,
                              description)
VALUES (1, 'LIKE_POST', 'LIKE_POST', '有人点赞了你的帖子', '{senderName} 点赞了你的帖子「{postTitle}」', '/post/{postId}',
        '帖子点赞通知模板'),
       (2, 'COMMENT_POST', 'COMMENT_POST', '有人评论了你的帖子', '{senderName} 评论了你的帖子「{postTitle}」',
        '/post/{postId}', '帖子评论通知模板'),
       (3, 'REPLY_COMMENT', 'REPLY_COMMENT', '有人回复了你的评论', '{senderName} 回复了你的评论', '/post/{postId}',
        '评论回复通知模板'),
       (4, 'FAVOUR_POST', 'FAVOUR_POST', '有人收藏了你的帖子', '{senderName} 收藏了你的帖子「{postTitle}」',
        '/post/{postId}', '帖子收藏通知模板'),
       (5, 'FOLLOW_USER', 'FOLLOW_USER', '有人关注了你', '{senderName} 关注了你', '/user/{senderId}',
        '用户关注通知模板'),
       (6, 'CONTEST_START_REMINDER', 'CONTEST_START_REMINDER', '比赛即将开始',
        '比赛「{contestTitle}」将在 {minutes} 分钟后开始', '/contest/{contestId}', '比赛开始提醒模板'),
       (7, 'CONTEST_END_REMINDER', 'CONTEST_END_REMINDER', '比赛即将结束',
        '比赛「{contestTitle}」将在 {minutes} 分钟后结束', '/contest/{contestId}', '比赛结束提醒模板'),
       (8, 'RATING_CHANGE', 'RATING_CHANGE', '比赛积分变化',
        '比赛「{contestTitle}」结束，你的积分从 {oldRating} 变为 {newRating}（{ratingChange:+}），排名第 {rank} 名',
        '/contest/{contestId}/ranking', '积分变化通知模板'),
       (9, 'RANK_PROMOTION', 'RANK_PROMOTION', '排名提升',
        '恭喜！你的积分达到 {newRating}，首次进入全站前 {milestone} 名', '/ranking', '排名提升通知模板'),
       (10, 'SYSTEM_ANNOUNCEMENT', 'SYSTEM_ANNOUNCEMENT', '系统公告', '{title}', '/announcement/{announcementId}',
        '系统公告通知模板'),
       (11, 'EMERGENCY_NOTICE', 'EMERGENCY_NOTICE', '紧急通知', '{title}', '/notices/emergency', '紧急通知模板');

-- 创建分区表（可选，用于大数据量场景）
-- ALTER TABLE unified_message PARTITION BY RANGE (YEAR(create_time)) (
--     PARTITION p2024 VALUES LESS THAN (2025),
--     PARTITION p2025 VALUES LESS THAN (2026),
--     PARTITION p2026 VALUES LESS THAN (2027),
--     PARTITION p_future VALUES LESS THAN MAXVALUE
-- );
