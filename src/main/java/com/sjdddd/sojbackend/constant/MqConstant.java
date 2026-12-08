package com.sjdddd.sojbackend.constant;

/**
 * @author Shier
 * CreateTime 2023/6/24 16:26
 * MQ 信息
 */
public interface MqConstant {

    /**
     * 普通交换机
     */
    String CODE_EXCHANGE_NAME = "code_exchange";
    String CODE_QUEUE = "code_queue";
    String CODE_ROUTING_KEY = "code_routingKey";
    String CODE_DIRECT_EXCHANGE = "direct";

    /**
     * 死信队列交换机
     */
    String CODE_DLX_EXCHANGE = "code-dlx-exchange";

    /**
     * 死信队列
     */
    String CODE_DLX_QUEUE = "code_dlx_queue";

    /**
     * 死信队列路由键
     */
    String CODE_DLX_ROUTING_KEY = "code_dlx_routingKey";

    /**
     * 比赛判题队列
     */
    String CONTEST_CODE_DLX_EXCHANGE = "contest-code-dlx-exchange";
    String CONTEST_CODE_DLX_QUEUE = "contest_code_dlx_queue";
    String CONTEST_CODE_DLX_ROUTING_KEY = "contest_code_dlx_routingKey";

    String CONTEST_CODE_EXCHANGE_NAME = "contest_code_exchange";
    String CONTEST_CODE_QUEUE = "contest_code_queue";
    String CONTEST_CODE_ROUTING_KEY = "contest_code_routingKey";
}
