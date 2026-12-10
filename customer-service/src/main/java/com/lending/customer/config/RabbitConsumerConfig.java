package com.lending.customer.config;

import com.lending.common.messaging.RabbitTopologyConstants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConsumerConfig {

    @Bean
    public TopicExchange lendingEventsExchange() {
        return ExchangeBuilder.topicExchange(RabbitTopologyConstants.LENDING_EVENTS_EXCHANGE)
                .durable(true)
                .build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(RabbitTopologyConstants.LENDING_DLX_EXCHANGE)
                .durable(true)
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(RabbitTopologyConstants.QUEUE_DLQ).build();
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with(RabbitTopologyConstants.QUEUE_CUSTOMER_LIMIT_SYNC);
    }

    @Bean
    public Queue customerLimitSyncQueue() {
        return QueueBuilder.durable(RabbitTopologyConstants.QUEUE_CUSTOMER_LIMIT_SYNC)
                .withArgument("x-dead-letter-exchange", RabbitTopologyConstants.LENDING_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitTopologyConstants.QUEUE_CUSTOMER_LIMIT_SYNC)
                .build();
    }

    @Bean
    public Binding loanDisbursedBinding() {
        return BindingBuilder.bind(customerLimitSyncQueue())
                .to(lendingEventsExchange())
                .with(RabbitTopologyConstants.RK_LOAN_DISBURSED);
    }

    @Bean
    public Binding loanRepaidBinding() {
        return BindingBuilder.bind(customerLimitSyncQueue())
                .to(lendingEventsExchange())
                .with(RabbitTopologyConstants.RK_LOAN_REPAID);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
