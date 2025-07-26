package com.sjdddd.sojbackend.constant;

/**
 * 比赛相关枚举
 */
public interface ContestEnum {
    
    /**
     * 比赛类型枚举
     */
    enum ContestType {
        ACM("ACM", "ACM赛制"),
        OI("OI", "OI赛制"),
        IOI("IOI", "IOI赛制");
        
        private final String code;
        private final String desc;
        
        ContestType(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getDesc() {
            return desc;
        }
    }
    
    /**
     * 比赛状态枚举
     */
    enum ContestStatus {
        WAITING("WAITING", "等待开始"),
        RUNNING("RUNNING", "进行中"),
        ENDED("ENDED", "已结束");
        
        private final String code;
        private final String desc;
        
        ContestStatus(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getDesc() {
            return desc;
        }
    }
    
    /**
     * 报名状态枚举
     */
    enum RegistrationStatus {
        PENDING("PENDING", "待审核"),
        APPROVED("APPROVED", "已通过"),
        REJECTED("REJECTED", "已拒绝");
        
        private final String code;
        private final String desc;
        
        RegistrationStatus(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getDesc() {
            return desc;
        }
    }
    
    /**
     * 虚拟参赛状态枚举
     */
    enum VirtualStatus {
        WAITING("WAITING", "等待开始"),
        RUNNING("RUNNING", "进行中"),
        ENDED("ENDED", "已结束");
        
        private final String code;
        private final String desc;
        
        VirtualStatus(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getDesc() {
            return desc;
        }
    }
    
    /**
     * 提交状态枚举
     */
    enum SubmitStatus {
        WAITING(0, "等待判题"),
        JUDGING(1, "判题中"),
        ACCEPTED(2, "通过"),
        WRONG_ANSWER(3, "答案错误"),
        TIME_LIMIT_EXCEEDED(4, "时间超限"),
        MEMORY_LIMIT_EXCEEDED(5, "内存超限"),
        COMPILE_ERROR(6, "编译错误"),
        RUNTIME_ERROR(7, "运行时错误"),
        SYSTEM_ERROR(8, "系统错误");
        
        private final int code;
        private final String desc;
        
        SubmitStatus(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }
        
        public int getCode() {
            return code;
        }
        
        public String getDesc() {
            return desc;
        }
    }
    
    /**
     * 积分变化原因枚举
     */
    enum RatingChangeReason {
        CONTEST("比赛结果", "参加比赛获得的积分变化"),
        MANUAL("手动调整", "管理员手动调整积分"),
        SYSTEM("系统调整", "系统自动调整积分");
        
        private final String code;
        private final String desc;
        
        RatingChangeReason(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getDesc() {
            return desc;
        }
    }
    
    /**
     * 权限类型枚举
     */
    enum PermissionType {
        VIEW("VIEW", "查看权限"),
        PARTICIPATE("PARTICIPATE", "参与权限"),
        MANAGE("MANAGE", "管理权限"),
        ADMIN("ADMIN", "管理员权限");
        
        private final String code;
        private final String desc;
        
        PermissionType(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getDesc() {
            return desc;
        }
    }
}