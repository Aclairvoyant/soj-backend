package com.sjdddd.sojbackend.mq;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;

import java.util.HashMap;
import java.util.Map;

import static com.sjdddd.sojbackend.constant.MqConstant.*;


/**
 * 用于创建测试程序用到的交换机和队列（只用在程序启动前执行一次）
 *
 * @author Shier
 */
@Slf4j
public class CodeMqInitMain {

    public static void doInitCodeMq() {
        try {
            ConnectionFactory factory = new ConnectionFactory();
            // todo 配置远程服务MQ信息
            factory.setHost("47.101.68.54");
            factory.setPassword("shenjiadong1010");
            factory.setUsername("soj");
            Connection connection = factory.newConnection();
            Channel channel = connection.createChannel();
            String codeExchangeName = CODE_EXCHANGE_NAME;
            channel.exchangeDeclare(codeExchangeName, CODE_DIRECT_EXCHANGE);

            // 创建 code 队列
            String codeQueue = CODE_QUEUE;
            Map<String, Object> codeMap = new HashMap<>();

            // code队列绑定死信交换机
            codeMap.put("x-dead-letter-exchange", CODE_DLX_EXCHANGE);
            codeMap.put("x-dead-letter-routing-key", CODE_DLX_ROUTING_KEY);
            channel.queueDeclare(codeQueue, true, false, false, codeMap);
            channel.queueBind(codeQueue, codeExchangeName, CODE_ROUTING_KEY);

            // 创建死信队列和死信交换机
            // 创建死信队列
            channel.queueDeclare(CODE_DLX_QUEUE, true, false, false, null);
            // 创建死信交换机
            channel.exchangeDeclare(CODE_DLX_EXCHANGE, CODE_DIRECT_EXCHANGE);
            channel.queueBind(CODE_DLX_QUEUE, CODE_DLX_EXCHANGE, CODE_DLX_ROUTING_KEY);

            // 创建 contest 队列和交换机
            String contestExchangeName = CONTEST_CODE_EXCHANGE_NAME;
            channel.exchangeDeclare(contestExchangeName, CODE_DIRECT_EXCHANGE);

            // 创建 contest 队列
            String contestQueue = CONTEST_CODE_QUEUE;
            Map<String, Object> contestMap = new HashMap<>();
            
            // contest队列绑定死信交换机
            contestMap.put("x-dead-letter-exchange", CODE_DLX_EXCHANGE);
            contestMap.put("x-dead-letter-routing-key", CODE_DLX_ROUTING_KEY);
            channel.queueDeclare(contestQueue, true, false, false, contestMap);
            channel.queueBind(contestQueue, contestExchangeName, CONTEST_CODE_ROUTING_KEY);

            log.info("消息队列启动成功！");
        } catch (Exception e) {
            log.error("消息队列启动失败");
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        doInitCodeMq();
    }
}
