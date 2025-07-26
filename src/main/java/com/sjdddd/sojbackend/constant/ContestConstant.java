package com.sjdddd.sojbackend.constant;

/**
 * 比赛常量
 */
public interface ContestConstant {
    
    /**
     * 比赛类型
     */
    int TYPE_ACM = 1;
    int TYPE_OI = 2;
    int TYPE_IOI = 3;
    
    /**
     * 比赛状态
     */
    int STATUS_WAITING = 0;
    int STATUS_RUNNING = 1;
    int STATUS_ENDED = 2;
    
    /**
     * 报名状态
     */
    int REGISTRATION_STATUS_PENDING = 0;
    int REGISTRATION_STATUS_APPROVED = 1;
    int REGISTRATION_STATUS_REJECTED = 2;
    
    /**
     * 虚拟参赛状态
     */
    int VIRTUAL_STATUS_WAITING = 0;
    int VIRTUAL_STATUS_RUNNING = 1;
    int VIRTUAL_STATUS_ENDED = 2;
    
    /**
     * 提交状态
     */
    int SUBMIT_STATUS_WAITING = 0;
    int SUBMIT_STATUS_JUDGING = 1;
    int SUBMIT_STATUS_ACCEPTED = 2;
    int SUBMIT_STATUS_WRONG_ANSWER = 3;
    int SUBMIT_STATUS_TIME_LIMIT_EXCEEDED = 4;
    int SUBMIT_STATUS_MEMORY_LIMIT_EXCEEDED = 5;
    int SUBMIT_STATUS_COMPILE_ERROR = 6;
    int SUBMIT_STATUS_RUNTIME_ERROR = 7;
    int SUBMIT_STATUS_SYSTEM_ERROR = 8;
    
    /**
     * 默认积分
     */
    int DEFAULT_RATING = 1500;
    
    /**
     * 积分变化原因
     */
    String RATING_CHANGE_REASON_CONTEST = "比赛结果";
    String RATING_CHANGE_REASON_MANUAL = "手动调整";
    String RATING_CHANGE_REASON_SYSTEM = "系统调整";
    
    /**
     * 排名相关
     */
    int MAX_RANK_DISPLAY = 1000;
    int RANK_UPDATE_INTERVAL = 30; // 秒
    
    /**
     * 比赛限制
     */
    int MAX_CONTEST_DURATION = 24 * 60; // 24小时，单位：分钟
    int MIN_CONTEST_DURATION = 30; // 30分钟，单位：分钟
    int MAX_PARTICIPANTS = 10000;
    int MAX_PROBLEMS_PER_CONTEST = 20;
    
    /**
     * 虚拟参赛限制
     */
    int MAX_VIRTUAL_DURATION = 24 * 60; // 24小时，单位：分钟
    int VIRTUAL_PARTICIPATION_LIMIT = 100; // 每个用户最多100次虚拟参赛
    
    /**
     * 缓存相关
     */
    String CACHE_PREFIX_CONTEST = "contest:";
    String CACHE_PREFIX_RANKING = "contest:ranking:";
    String CACHE_PREFIX_SUBMISSION = "contest:submission:";
    String CACHE_PREFIX_VIRTUAL = "contest:virtual:";
    
    /**
     * 权限相关
     */
    String PERMISSION_VIEW = "VIEW";
    String PERMISSION_PARTICIPATE = "PARTICIPATE";
    String PERMISSION_MANAGE = "MANAGE";
    String PERMISSION_ADMIN = "ADMIN";
    
    /**
     * 比赛公开状态
     */
    int CONTEST_PUBLIC = 1;
    int CONTEST_PRIVATE = 0;
    
    /**
     * 虚拟参赛状态
     */
    int VIRTUAL_ENABLED = 1;
    int VIRTUAL_DISABLED = 0;
    
    /**
     * 题目别名
     */
    String[] PROBLEM_ALIASES = {"A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N", "O", "P", "Q", "R", "S", "T"};
    
    /**
     * 满分分值
     */
    int FULL_SCORE = 100;
    
    /**
     * 积分功能
     */
    int RATING_ENABLED = 1;
    int RATING_DISABLED = 0;
    
    /**
     * ACM赛制默认罚时（分钟）
     */
    int DEFAULT_PENALTY_TIME = 20;
}