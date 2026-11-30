package com.azure.config;

import com.azure.mq.RabbitConstants;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecovererWithConfirms;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    /**
     * 创建优惠券订单创建的队列
     */
    @Bean
    public Queue couponOrderCreateQueue() {
        return new Queue(RabbitConstants.COUPON_ORDER_CREATE_QUEUE);
    }

    /**
    * 创建优惠券订单创建的死信队列和死信交换机，并将二者绑定
    */
    @Bean
    public Declarables couponOrderCreateDeadLetterTopology() {
        DirectExchange exchange = new DirectExchange(RabbitConstants.COUPON_ORDER_CREATE_DLX);
        Queue queue = new Queue(RabbitConstants.COUPON_ORDER_CREATE_DLQ);
        return new Declarables(exchange, queue, BindingBuilder.bind(queue)
                .to(exchange)
                .with(RabbitConstants.COUPON_ORDER_CREATE_FAILED_ROUTING_KEY));
    }

    /**
     * 配置创建建单消费者的工厂
     */
    @Bean
    public SimpleRabbitListenerContainerFactory couponOrderCreateListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory,
            RabbitTemplate rabbitTemplate) {
        // 创建工厂对象，并将默认配置应用到工厂中
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);

        // 创建重试耗尽后的处理器
        RepublishMessageRecovererWithConfirms recoverer = new RepublishMessageRecovererWithConfirms(
                rabbitTemplate,
                RabbitConstants.COUPON_ORDER_CREATE_DLX,                // 死信交换机
                RabbitConstants.COUPON_ORDER_CREATE_FAILED_ROUTING_KEY, // 死信路由键
                CachingConnectionFactory.ConfirmType.CORRELATED         // 配置发送确认机制
        );

        // 设置重试次数，间隔和，以及超过重试次数后的处理器
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(3)
                .backOffOptions(1000, 1.0, 1000)
                .recoverer(recoverer)
                .build());
        factory.setDefaultRequeueRejected(true);    // 如果死信转发失败，是否重新入队
        return factory;
    }

    /**
     * 设置消息转换器
     */
    @Bean
    public Jackson2JsonMessageConverter rabbitMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
