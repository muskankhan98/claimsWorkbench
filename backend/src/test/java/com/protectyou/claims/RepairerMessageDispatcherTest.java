package com.protectyou.claims;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import com.protectyou.claims.domain.MessageStatus;
import com.protectyou.claims.domain.RepairerMessage;
import com.protectyou.claims.messaging.MessageDeliveryService;
import com.protectyou.claims.messaging.RepairerGateway;
import com.protectyou.claims.messaging.RepairerMessageDispatcher;
import com.protectyou.claims.repository.RepairerMessageRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

class RepairerMessageDispatcherTest {

    private final RepairerMessageRepository repo = mock(RepairerMessageRepository.class);
    private final RepairerGateway gateway = mock(RepairerGateway.class);
    private final MessageDeliveryService delivery = mock(MessageDeliveryService.class);
    private final RepairerMessageDispatcher dispatcher = new RepairerMessageDispatcher(repo, gateway, delivery);

    private RepairerMessage message(long id) {
        RepairerMessage m = new RepairerMessage();
        m.setId(id);
        return m;
    }

    @Test
    void marksSentOnSuccess() {
        when(repo.findByStatusWithDetails(eq(MessageStatus.PENDING), any(Pageable.class))).thenReturn(List.of(message(1)));

        dispatcher.dispatchPending();

        verify(delivery).markSent(1L);
        verify(delivery, never()).markFailedAttempt(anyLong(), anyString());
    }

    @Test
    void oneFailureDoesNotBlockTheRestOfTheBatch() {
        RepairerMessage bad = message(1);
        RepairerMessage good = message(2);
        when(repo.findByStatusWithDetails(eq(MessageStatus.PENDING), any(Pageable.class))).thenReturn(List.of(bad, good));
        doThrow(new RepairerGateway.DeliveryException("boom")).when(gateway).send(bad);

        dispatcher.dispatchPending();

        verify(delivery).markFailedAttempt(1L, "boom");
        verify(delivery).markSent(2L);
    }
}
