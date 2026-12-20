package com.protectyou.claims.service;

import static com.protectyou.claims.service.Exceptions.*;
import static com.protectyou.claims.web.Dtos.*;

import com.protectyou.claims.domain.*;
import com.protectyou.claims.repository.*;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {

    private final RepairerMessageRepository messages;
    private final ClaimRepository claims;
    private final RepairerRepository repairers;
    private final ClaimEventRepository events;
    private final Clock clock;

    public MessageService(RepairerMessageRepository messages, ClaimRepository claims, RepairerRepository repairers,
                          ClaimEventRepository events, Clock clock) {
        this.messages = messages;
        this.claims = claims;
        this.repairers = repairers;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Synchronous part: persist the message (PENDING) and an audit event in one transaction.
     * Actual delivery to the partner happens asynchronously, so a slow or down partner never blocks the adjuster.
     */
    @Transactional
    public MessageView queue(long claimId, MessageRequest req, String actor) {
        Claim claim = claims.findById(claimId).orElseThrow(() -> new NotFoundException("Claim", claimId));
        Repairer repairer = repairers.findById(req.repairerId())
                .orElseThrow(() -> new NotFoundException("Repairer", req.repairerId()));
        if (!repairer.getMarket().equals(claim.getMarket())) {
            throw new BusinessRuleException("Repairer " + repairer.getName() + " does not operate in market "
                    + claim.getMarket() + ".");
        }

        RepairerMessage m = new RepairerMessage();
        m.setClaim(claim);
        m.setRepairer(repairer);
        m.setBody(req.body().trim());
        m.setSentBy(actor);
        m.setStatus(MessageStatus.PENDING);
        m.setCreatedAt(clock.instant());
        messages.save(m);
        events.save(ClaimEvent.of(claim, EventType.MESSAGE_QUEUED, "Message to " + repairer.getName(), actor));
        return toView(m);
    }

    @Transactional(readOnly = true)
    public List<MessageView> list(long claimId) {
        if (!claims.existsById(claimId)) throw new NotFoundException("Claim", claimId);
        return messages.findForClaim(claimId).stream().map(MessageService::toView).toList();
    }

    @Transactional
    public MessageView retry(long messageId) {
        RepairerMessage m = messages.findById(messageId).orElseThrow(() -> new NotFoundException("Message", messageId));
        if (m.getStatus() != MessageStatus.FAILED) {
            throw new BusinessRuleException("Only FAILED messages can be retried.");
        }
        m.setStatus(MessageStatus.PENDING);
        m.setAttempts(0);
        return toView(m);
    }

    static MessageView toView(RepairerMessage m) {
        return new MessageView(m.getId(), m.getRepairer().getId(), m.getRepairer().getName(), m.getBody(),
                m.getStatus(), m.getAttempts(), m.getLastError(), m.getSentBy(), m.getCreatedAt(), m.getSentAt());
    }
}
