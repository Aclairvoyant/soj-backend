package com.sjdddd.sojbackend.constant;

/**
 * 比赛配置常量
 */
public interface ContestConfigConstant {
    
    /**
     * ACM 赛制配置
     */
    interface ACM {
        int WRONG_ANSWER_PENALTY = 20; // 错误答案罚时(分钟)
        int AC_SCORE = 1; // AC得分
        boolean SHOW_RANK_DURING_CONTEST = true; // 比赛期间显示排名
        boolean ALLOW_CLARIFICATION = true; // 允许澄清
        String RANKING_RULE = "solved_count_desc,total_time_asc"; // 排名规则
    }
    
    /**
     * OI 赛制配置
     */
    interface OI {
        boolean SHOW_RANK_DURING_CONTEST = false; // 比赛期间不显示排名
        boolean ALLOW_PARTIAL_SCORE = true; // 允许部分得分
        String RANKING_RULE = "total_score_desc,submit_time_asc"; // 排名规则
        int MAX_SCORE_PER_PROBLEM = 100; // 每题最高分
    }
    
    /**
     * IOI 赛制配置
     */
    interface IOI {
        boolean SHOW_RANK_DURING_CONTEST = true; // 比赛期间显示排名
        boolean ALLOW_PARTIAL_SCORE = true; // 允许部分得分
        boolean ALLOW_MULTIPLE_SUBMIT = true; // 允许多次提交
        String RANKING_RULE = "total_score_desc,submit_time_asc"; // 排名规则
        int MAX_SCORE_PER_PROBLEM = 100; // 每题最高分
        int SUBTASK_SCORE_DISPLAY_MODE = 1; // 子任务得分显示模式
    }
    
    /**
     * 判题配置
     */
    interface Judge {
        int TIME_LIMIT_DEFAULT = 1000; // 默认时间限制(ms)
        int MEMORY_LIMIT_DEFAULT = 256; // 默认内存限制(MB)
        int STACK_LIMIT_DEFAULT = 128; // 默认栈限制(MB)
        String[] SUPPORTED_LANGUAGES = {"cpp", "java", "python", "c", "javascript", "go"};
    }
    
    /**
     * 通知配置
     */
    interface Notification {
        int CONTEST_START_REMIND_TIME = 15; // 比赛开始提醒时间(分钟)
        int CONTEST_END_REMIND_TIME = 30; // 比赛结束提醒时间(分钟)
        int RANKING_UPDATE_INTERVAL = 30; // 排名更新间隔(秒)
        boolean ENABLE_WEBSOCKET_PUSH = true; // 启用WebSocket推送
        boolean ENABLE_EMAIL_NOTIFICATION = false; // 启用邮件通知
    }
    
    /**
     * 分页配置
     */
    interface Pagination {
        int DEFAULT_PAGE_SIZE = 20;
        int MAX_PAGE_SIZE = 100;
        int RANKING_PAGE_SIZE = 50;
        int SUBMISSION_PAGE_SIZE = 20;
    }
    
    /**
     * 文件上传配置
     */
    interface Upload {
        String[] ALLOWED_EXTENSIONS = {".cpp", ".java", ".py", ".c", ".js", ".go"};
        int MAX_FILE_SIZE = 64 * 1024; // 64KB
        int MAX_CODE_LENGTH = 65536; // 最大代码长度
    }
    
    /**
     * 安全配置
     */
    interface Security {
        int MAX_LOGIN_ATTEMPTS = 5; // 最大登录尝试次数
        int LOGIN_LOCKOUT_TIME = 300; // 登录锁定时间(秒)
        int SESSION_TIMEOUT = 3600; // 会话超时时间(秒)
        boolean ENABLE_RATE_LIMITING = true; // 启用限流
        int API_RATE_LIMIT_PER_MINUTE = 100; // 每分钟API调用限制
    }
}