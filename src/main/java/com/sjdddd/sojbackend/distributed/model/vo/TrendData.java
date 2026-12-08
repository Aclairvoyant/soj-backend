package com.sjdddd.sojbackend.distributed.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 趋势数据
 */
@Data
public class TrendData implements Serializable {

    /**
     * 日期
     */
    private String date;

    /**
     * 数量
     */
    private Long count;

    private static final long serialVersionUID = 1L;
}