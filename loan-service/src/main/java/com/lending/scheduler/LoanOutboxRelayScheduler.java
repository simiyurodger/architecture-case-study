package com.lending.loan.scheduler;

import com.lending.common.messaging.RabbitTopologyConstants;
import com.lending.common.outbox.AbstractOutboxRelay;
import com.lending.data.repository.command.OutboxEventCommandRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LoanOutboxRelayScheduler extends AbstractOutboxRelay {

    public LoanOutboxRelayScheduler(
            OutboxEventCommandRepository outboxRepository,
            RabbitTemplate rabbitTemplate
    ) {
        super(outboxRepository, rabbitTemplate);
    }

    @Override
    protected String exchangeName() {
        return RabbitTopologyConstants.LENDING_EVENTS_EXCHANGE;
    }

    @Scheduled(fixedDelayString = "${outbox.poll-interval-ms:2000}")
    public void pollAndPublish() {
        relayPendingEvents();
    }
}
