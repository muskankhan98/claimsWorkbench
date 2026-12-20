package com.protectyou.claims.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "repairer_message")
@Getter @Setter @NoArgsConstructor
public class RepairerMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repairer_id")
    private Repairer repairer;

    private String body;

    @Enumerated(EnumType.STRING)
    private MessageStatus status = MessageStatus.PENDING;

    private int attempts;
    private String lastError;
    private String sentBy;
    private Instant createdAt;
    private Instant sentAt;
}
