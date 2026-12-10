package com.lending.notification.config;

import com.lending.common.messaging.RabbitTopologyConstants;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitNotificationConfig {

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
    public Binding notificationDeadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with(RabbitTopologyConstants.QUEUE_NOTIFICATION_DISPATCH);
    }

    @Bean
    public Queue notificationDispatchQueue() {
        return QueueBuilder.durable(RabbitTopologyConstants.QUEUE_NOTIFICATION_DISPATCH)
                .withArgument("x-dead-letter-exchange", RabbitTopologyConstants.LENDING_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitTopologyConstants.QUEUE_NOTIFICATION_DISPATCH)
                .build();
    }

    @Bean
    public Binding allLoanEventsBinding() {
        return BindingBuilder.bind(notificationDispatchQueue())
                .to(lendingEventsExchange())
                .with("loan.#");
    }
}
