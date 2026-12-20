package com.protectyou.claims.messaging;

import com.protectyou.claims.domain.MessageStatus;
import com.protectyou.claims.domain.RepairerMessage;
import com.protectyou.claims.repository.RepairerMessageRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls the outbox table and delivers pending messages. Delivery is at-least-once;
 * a single-instance poller is sufficient here (multi-instance would need SKIP LOCKED, see ADR-003).
 */
@Component
public class RepairerMessageDispatcher {
    private static final Logger log = LoggerFactory.getLogger(RepairerMessageDispatcher.class);
    private static final int BATCH = 20;

    private final RepairerMessageRepository messages;
    private final RepairerGateway gateway;
    private final MessageDeliveryService delivery;

    public RepairerMessageDispatcher(RepairerMessageRepository messages, RepairerGateway gateway,
                                     MessageDeliveryService delivery) {
        this.messages = messages;
        this.gateway = gateway;
        this.delivery = delivery;
    }

    @Scheduled(fixedDelayString = "${claims.dispatch-interval-ms:5000}")
    public void dispatchPending() {
        List<RepairerMessage> pending = messages.findByStatusWithDetails(MessageStatus.PENDING, PageRequest.of(0, BATCH));
        for (RepairerMessage m : pending) {
            try {
                gateway.send(m);
                delivery.markSent(m.getId());
            } catch (RuntimeException ex) {
                log.warn("Delivery of message {} failed: {}", m.getId(), ex.getMessage());
                delivery.markFailedAttempt(m.getId(), ex.getMessage());
            }
        }
    }
}
