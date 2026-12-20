package com.protectyou.claims.messaging;

import com.protectyou.claims.domain.RepairerMessage;

/** Port to the partner-repairer system. Real implementation would be an HTTP/queue client. */
public interface RepairerGateway {

    /** @throws DeliveryException if the partner could not be reached or rejected the message */
    void send(RepairerMessage message);

    class DeliveryException extends RuntimeException {
        public DeliveryException(String message) {
            super(message);
        }
    }
}
