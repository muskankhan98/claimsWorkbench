package com.protectyou.claims.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Append-only audit trail entry. */
@Entity
@Table(name = "claim_event")
@Getter @Setter @NoArgsConstructor
public class ClaimEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    @Enumerated(EnumType.STRING)
    private EventType eventType;

    @Enumerated(EnumType.STRING)
    private ClaimStatus fromStatus;

    @Enumerated(EnumType.STRING)
    private ClaimStatus toStatus;

    private String note;
    private String actor;
    private Instant createdAt;

    public static ClaimEvent of(Claim claim, EventType type, String note, String actor) {
        ClaimEvent e = new ClaimEvent();
        e.claim = claim;
        e.eventType = type;
        e.note = note;
        e.actor = actor;
        e.createdAt = Instant.now();
        return e;
    }

    public static ClaimEvent statusChange(Claim claim, ClaimStatus from, ClaimStatus to, String note, String actor) {
        ClaimEvent e = of(claim, EventType.STATUS_CHANGE, note, actor);
        e.fromStatus = from;
        e.toStatus = to;
        return e;
    }
}
