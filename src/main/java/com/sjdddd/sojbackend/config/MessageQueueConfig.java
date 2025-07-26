package com.sjdddd.sojbackend.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 统一消息队列配置
 */
@Configuration
public class MessageQueueConfig {
    
    // ========== 队列名称常量 ==========
    
    /**
     * 普通消息队列
     */
    public static final String MESSAGE_QUEUE = "unified.message.queue";
    public static final String MESSAGE_EXCHANGE = "unified.message.exchange";
    public static final String MESSAGE_ROUTING_KEY = "unified.message.routing";
    
    /**
     * 批量消息队列
     */
    public static final String BATCH_MESSAGE_QUEUE = "unified.message.batch.queue";
    public static final String BATCH_MESSAGE_EXCHANGE = "unified.message.batch.exchange";
    public static final String BATCH_MESSAGE_ROUTING_KEY = "unified.message.batch.routing";
    
    /**
     * 实时推送队列
     */
    public static final String REALTIME_QUEUE = "unified.message.realtime.queue";
    public static final String REALTIME_EXCHANGE = "unified.message.realtime.exchange";
    public static final String REALTIME_ROUTING_KEY = "unified.message.realtime.routing";
    
    /**
     * 延迟消息队列（用于定时提醒）
     */
    public static final String DELAY_MESSAGE_QUEUE = "unified.message.delay.queue";
    public static final String DELAY_MESSAGE_EXCHANGE = "unified.message.delay.exchange";
    public static final String DELAY_MESSAGE_ROUTING_KEY = "unified.message.delay.routing";
    
    /**
     * 死信队列
     */
    public static final String DLX_QUEUE = "unified.message.dlx.queue";
    public static final String DLX_EXCHANGE = "unified.message.dlx.exchange";
    public static final String DLX_ROUTING_KEY = "unified.message.dlx.routing";
    
    // ========== 交换机配置 ==========
    
    @Bean
    public DirectExchange messageExchange() {
        return new DirectExchange(MESSAGE_EXCHANGE, true, false);
    }
    
    @Bean
    public DirectExchange batchMessageExchange() {
        return new DirectExchange(BATCH_MESSAGE_EXCHANGE, true, false);
    }
    
    @Bean
    public DirectExchange realtimeExchange() {
        return new DirectExchange(REALTIME_EXCHANGE, true, false);
    }
    
    @Bean
    public DirectExchange delayMessageExchange() {
        return new DirectExchange(DELAY_MESSAGE_EXCHANGE, true, false);
    }
    
    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }
    
    // ========== 队列配置 ==========
    
    @Bean
    public Queue messageQueue() {
        return QueueBuilder.durable(MESSAGE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DLX_ROUTING_KEY)
                .withArgument("x-message-ttl", 3600000) // 1小时TTL
                .build();
    }
    
    @Bean
    public Queue batchMessageQueue() {
        return QueueBuilder.durable(BATCH_MESSAGE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DLX_ROUTING_KEY)
                .build();
    }
    
    @Bean
    public Queue realtimeQueue() {
        return QueueBuilder.durable(REALTIME_QUEUE)
                .withArgument("x-message-ttl", 300000) // 5分钟TTL
                .build();
    }
    
    @Bean
    public Queue delayMessageQueue() {
        return QueueBuilder.durable(DELAY_MESSAGE_QUEUE)
                .withArgument("x-dead-letter-exchange", MESSAGE_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", MESSAGE_ROUTING_KEY)
                .build();
    }
    
    @Bean
    public Queue dlxQueue() {
        return QueueBuilder.durable(DLX_QUEUE).build();
    }
    
    // ========== 绑定配置 ==========
    
    @Bean
    public Binding messageBinding() {
        return BindingBuilder.bind(messageQueue()).to(messageExchange()).with(MESSAGE_ROUTING_KEY);
    }
    
    @Bean
    public Binding batchMessageBinding() {
        return BindingBuilder.bind(batchMessageQueue()).to(batchMessageExchange()).with(BATCH_MESSAGE_ROUTING_KEY);
    }
    
    @Bean
    public Binding realtimeBinding() {
        return BindingBuilder.bind(realtimeQueue()).to(realtimeExchange()).with(REALTIME_ROUTING_KEY);
    }
    
    @Bean
    public Binding delayMessageBinding() {
        return BindingBuilder.bind(delayMessageQueue()).to(delayMessageExchange()).with(DELAY_MESSAGE_ROUTING_KEY);
    }
    
    @Bean
    public Binding dlxBinding() {
        return BindingBuilder.bind(dlxQueue()).to(dlxExchange()).with(DLX_ROUTING_KEY);
    }
    
    // ========== RabbitTemplate配置 ==========
    
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(new Jackson2JsonMessageConverter());
        template.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
                // 消息发送失败处理
                System.err.println("Message send failed: " + cause);
            }
        });
        template.setReturnsCallback(returned -> {
            // 消息路由失败处理
            System.err.println("Message returned: " + returned.getMessage());
        });
        return template;
    }
    
    // ========== 监听器容器配置 ==========
    
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(new Jackson2JsonMessageConverter());
        factory.setConcurrentConsumers(3);
        factory.setMaxConcurrentConsumers(10);
        factory.setPrefetchCount(10);
        return factory;
    }
}
