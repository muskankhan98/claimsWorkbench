package com.protectyou.claims.messaging;

import com.protectyou.claims.config.ClaimsProperties;
import com.protectyou.claims.domain.RepairerMessage;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Stand-in for the partner system. Fails randomly so retry/failure paths are visible in the demo. */
@Component
public class SimulatedRepairerGateway implements RepairerGateway {
    private static final Logger log = LoggerFactory.getLogger(SimulatedRepairerGateway.class);
    private final double failureRate;

    public SimulatedRepairerGateway(ClaimsProperties props) {
        this.failureRate = props.simulatedFailureRate();
    }

    @Override
    public void send(RepairerMessage message) {
        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            throw new DeliveryException("Repairer endpoint timed out (simulated)");
        }
        log.info("Delivered message {} for claim {} to repairer {}", message.getId(),
                message.getClaim().getClaimNumber(), message.getRepairer().getName());
    }
}
