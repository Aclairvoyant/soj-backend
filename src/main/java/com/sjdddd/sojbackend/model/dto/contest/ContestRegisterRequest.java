package com.sjdddd.sojbackend.model.dto.contest;

import lombok.Data;

import java.io.Serializable;

/**
 * 比赛报名请求
 */
@Data
public class ContestRegisterRequest implements Serializable {
    
    /**
     * 比赛密码（私有比赛）
     */
    private String password;
    
    private static final long serialVersionUID = 1L;
}