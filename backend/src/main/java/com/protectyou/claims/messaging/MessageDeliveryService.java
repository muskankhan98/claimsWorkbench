package com.protectyou.claims.messaging;

import com.protectyou.claims.config.ClaimsProperties;
import com.protectyou.claims.domain.MessageStatus;
import com.protectyou.claims.domain.RepairerMessage;
import com.protectyou.claims.repository.RepairerMessageRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Short, separate transactions to record delivery outcomes (the gateway call itself is not in a transaction). */
@Service
public class MessageDeliveryService {

    private final RepairerMessageRepository messages;
    private final ClaimsProperties props;
    private final Clock clock;

    public MessageDeliveryService(RepairerMessageRepository messages, ClaimsProperties props, Clock clock) {
        this.messages = messages;
        this.props = props;
        this.clock = clock;
    }

    @Transactional
    public void markSent(long id) {
        messages.findById(id).ifPresent(m -> {
            m.setAttempts(m.getAttempts() + 1);
            m.setStatus(MessageStatus.SENT);
            m.setSentAt(clock.instant());
            m.setLastError(null);
        });
    }

    @Transactional
    public void markFailedAttempt(long id, String error) {
        messages.findById(id).ifPresent(m -> {
            m.setAttempts(m.getAttempts() + 1);
            m.setLastError(truncate(error));
            if (m.getAttempts() >= props.maxDeliveryAttempts()) {
                m.setStatus(MessageStatus.FAILED);
            }
        });
    }

    private static String truncate(String s) {
        if (s == null) return "unknown error";
        return s.length() <= 500 ? s : s.substring(0, 500);
    }
}
