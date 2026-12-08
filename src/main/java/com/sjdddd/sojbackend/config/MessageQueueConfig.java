package com.sjdddd.sojbackend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static com.sjdddd.sojbackend.constant.MqConstant.*;

/**
 * 统一消息队列配置（包含站内消息队列与代码判题队列）
 */
@Configuration
@Slf4j
public class MessageQueueConfig {

    // ========== 站内消息队列名称常量 ==========

    public static final String MESSAGE_QUEUE = "unified.message.queue";
    public static final String MESSAGE_EXCHANGE = "unified.message.exchange";
    public static final String MESSAGE_ROUTING_KEY = "unified.message.routing";

    public static final String BATCH_MESSAGE_QUEUE = "unified.message.batch.queue";
    public static final String BATCH_MESSAGE_EXCHANGE = "unified.message.batch.exchange";
    public static final String BATCH_MESSAGE_ROUTING_KEY = "unified.message.batch.routing";

    public static final String REALTIME_QUEUE = "unified.message.realtime.queue";
    public static final String REALTIME_EXCHANGE = "unified.message.realtime.exchange";
    public static final String REALTIME_ROUTING_KEY = "unified.message.realtime.routing";

    public static final String DELAY_MESSAGE_QUEUE = "unified.message.delay.queue";
    public static final String DELAY_MESSAGE_EXCHANGE = "unified.message.delay.exchange";
    public static final String DELAY_MESSAGE_ROUTING_KEY = "unified.message.delay.routing";

    public static final String DLX_QUEUE = "unified.message.dlx.queue";
    public static final String DLX_EXCHANGE = "unified.message.dlx.exchange";
    public static final String DLX_ROUTING_KEY = "unified.message.dlx.routing";

    // ========== 站内消息交换机配置 ==========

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

    // ========== 站内消息队列配置 ==========

    @Bean
    public Queue messageQueue() {
        return QueueBuilder.durable(MESSAGE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DLX_ROUTING_KEY)
                .withArgument("x-message-ttl", 3600000)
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
                .withArgument("x-message-ttl", 300000)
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

    // ========== 站内消息绑定配置 ==========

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

    // ========== 代码判题队列声明（替代旧 CodeMqInitMain） ==========

    @Bean
    public DirectExchange codeExchange() {
        return new DirectExchange(CODE_EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange codeDlxExchange() {
        return new DirectExchange(CODE_DLX_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange contestCodeExchange() {
        return new DirectExchange(CONTEST_CODE_EXCHANGE_NAME, true, false);
    }

    @Bean
    public Queue codeQueue() {
        return QueueBuilder.durable(CODE_QUEUE)
                .withArgument("x-dead-letter-exchange", CODE_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", CODE_DLX_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue codeDlxQueue() {
        return QueueBuilder.durable(CODE_DLX_QUEUE).build();
    }

    @Bean
    public Queue contestCodeQueue() {
        return QueueBuilder.durable(CONTEST_CODE_QUEUE)
                .withArgument("x-dead-letter-exchange", CONTEST_CODE_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", CONTEST_CODE_DLX_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding codeBinding() {
        return BindingBuilder.bind(codeQueue()).to(codeExchange()).with(CODE_ROUTING_KEY);
    }

    @Bean
    public Binding codeDlxBinding() {
        return BindingBuilder.bind(codeDlxQueue()).to(codeDlxExchange()).with(CODE_DLX_ROUTING_KEY);
    }

    @Bean
    public Binding contestCodeBinding() {
        return BindingBuilder.bind(contestCodeQueue()).to(contestCodeExchange()).with(CONTEST_CODE_ROUTING_KEY);
    }

    @Bean public DirectExchange contestCodeDlxExchange() { return new DirectExchange(CONTEST_CODE_DLX_EXCHANGE,true,false); }
    @Bean public Queue contestCodeDlxQueue() { return QueueBuilder.durable(CONTEST_CODE_DLX_QUEUE).build(); }
    @Bean public Binding contestCodeDlxBinding() { return BindingBuilder.bind(contestCodeDlxQueue()).to(contestCodeDlxExchange()).with(CONTEST_CODE_DLX_ROUTING_KEY); }

    // ========== RabbitTemplate 配置 ==========

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMandatory(true);
        template.setMessageConverter(new JacksonJsonMessageConverter());
        template.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
                log.error("RabbitMQ message send failed: {}", cause);
            }
        });
        template.setReturnsCallback(returned ->
                log.error("RabbitMQ message returned: {}", returned.getMessage()));
        return template;
    }

    // ========== 监听器容器配置 ==========

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(new JacksonJsonMessageConverter());
        factory.setConcurrentConsumers(3);
        factory.setMaxConcurrentConsumers(10);
        factory.setPrefetchCount(10);
        return factory;
    }
}
