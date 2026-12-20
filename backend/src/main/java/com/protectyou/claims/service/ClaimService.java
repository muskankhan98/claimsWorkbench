package com.protectyou.claims.service;

import static com.protectyou.claims.service.Exceptions.*;
import static com.protectyou.claims.web.Dtos.*;

import com.protectyou.claims.config.ClaimsProperties;
import com.protectyou.claims.domain.*;
import com.protectyou.claims.repository.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClaimService {

    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final ClaimsProperties props;
    private final Clock clock;

    public ClaimService(ClaimRepository claims, ClaimEventRepository events, ClaimsProperties props, Clock clock) {
        this.claims = claims;
        this.events = events;
        this.props = props;
        this.clock = clock;
    }

    // ---------- reads ----------

    @Transactional(readOnly = true)
    public Page<ClaimSummary> search(Long adjusterId, List<ClaimStatus> statuses, ClaimType type, Priority priority,
                                     String market, String search, boolean overdueOnly, Pageable pageable) {
        Instant cutoff = overdueOnly ? slaCutoff() : null;
        var spec = ClaimSpecs.filter(adjusterId, statuses, type, priority, market, search, cutoff);
        return claims.findAll(spec, pageable).map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public ClaimDetail get(long id) {
        return toDetail(load(id));
    }

    @Transactional(readOnly = true)
    public List<EventView> events(long claimId) {
        ensureExists(claimId);
        return events.findByClaimIdOrderByCreatedAtDescIdDesc(claimId).stream()
                .map(e -> new EventView(e.getId(), e.getEventType(), e.getFromStatus(), e.getToStatus(),
                        e.getNote(), e.getActor(), e.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public CaseloadSummary caseloadSummary(Long adjusterId) {
        var rows = adjusterId == null ? claims.countByStatus() : claims.countByStatusForAdjuster(adjusterId);
        Map<ClaimStatus, Long> byStatus = new EnumMap<>(ClaimStatus.class);
        for (ClaimStatus s : ClaimStatus.values()) byStatus.put(s, 0L);
        rows.forEach(r -> byStatus.put(r.getStatus(), r.getCnt()));
        long open = byStatus.entrySet().stream().filter(e -> e.getKey().carriesExposure())
                .mapToLong(Map.Entry::getValue).sum();
        long overdue = claims.count(ClaimSpecs.filter(adjusterId, null, null, null, null, null, slaCutoff()));
        return new CaseloadSummary(byStatus, open, overdue, props.slaDays());
    }

    @Transactional(readOnly = true)
    public List<ExposureLine> exposure(Long adjusterId) {
        var rows = adjusterId == null
                ? claims.exposure(ClaimStatus.EXPOSURE_STATUSES)
                : claims.exposureForAdjuster(ClaimStatus.EXPOSURE_STATUSES, adjusterId);
        return rows.stream()
                .map(r -> new ExposureLine(r.getMarket(), r.getCurrency(), r.getOpenClaims(),
                        r.getReserve(), r.getPaid(), r.getReserve().subtract(r.getPaid())))
                .toList();
    }

    // ---------- commands ----------

    @Transactional
    public ClaimDetail transition(long id, TransitionRequest req, String actor) {
        Claim c = load(id);
        checkVersion(c, req.expectedVersion());

        ClaimStatus from = c.getStatus();
        ClaimStatus to = req.target();
        if (!from.canTransitionTo(to)) throw new InvalidTransitionException(from, to);

        boolean noteRequired = to == ClaimStatus.DENIED || to == ClaimStatus.INFO_REQUESTED;
        if (noteRequired && (req.note() == null || req.note().isBlank())) {
            throw new BusinessRuleException("A note explaining the reason is required when moving to " + to + ".");
        }
        if (to == ClaimStatus.CLOSED && c.outstanding().signum() != 0) {
            throw new BusinessRuleException("Cannot close a claim with outstanding reserve of "
                    + c.outstanding() + " " + c.getCurrency() + ". Pay it out or release the reserve first.");
        }

        c.setStatus(to);
        events.save(ClaimEvent.statusChange(c, from, to, blankToNull(req.note()), actor));
        return toDetail(claims.saveAndFlush(c));
    }

    @Transactional
    public ClaimDetail setReserve(long id, ReserveRequest req, String actor) {
        Claim c = load(id);
        checkVersion(c, req.expectedVersion());
        requireOpenForFinancials(c);

        BigDecimal newReserve = req.amount().setScale(2, RoundingMode.HALF_UP);
        if (newReserve.compareTo(c.getPaidAmount()) < 0) {
            throw new BusinessRuleException("Reserve cannot be lower than the amount already paid ("
                    + c.getPaidAmount() + " " + c.getCurrency() + ").");
        }
        BigDecimal limit = c.getPolicy().getCoverageLimit();
        if (newReserve.compareTo(limit) > 0) {
            throw new BusinessRuleException("Reserve exceeds the policy coverage limit of "
                    + limit + " " + c.getCurrency() + ".");
        }

        BigDecimal old = c.getReserveAmount();
        c.setReserveAmount(newReserve);
        events.save(ClaimEvent.of(c, EventType.RESERVE_CHANGE,
                "Reserve " + old + " -> " + newReserve + " " + c.getCurrency() + ". " + req.reason(), actor));
        return toDetail(claims.saveAndFlush(c));
    }

    @Transactional
    public ClaimDetail recordPayment(long id, PaymentRequest req, String actor) {
        Claim c = load(id);
        checkVersion(c, req.expectedVersion());
        requireOpenForFinancials(c);
        if (c.getStatus() != ClaimStatus.APPROVED && c.getStatus() != ClaimStatus.SETTLED) {
            throw new BusinessRuleException("Payments can only be recorded on APPROVED or SETTLED claims.");
        }

        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(c.outstanding()) > 0) {
            throw new BusinessRuleException("Payment of " + amount + " exceeds the outstanding reserve of "
                    + c.outstanding() + " " + c.getCurrency() + ". Increase the reserve first.");
        }

        c.setPaidAmount(c.getPaidAmount().add(amount));
        String note = "Paid " + amount + " " + c.getCurrency() + (req.note() == null || req.note().isBlank() ? "" : ". " + req.note());
        events.save(ClaimEvent.of(c, EventType.PAYMENT, note, actor));
        return toDetail(claims.saveAndFlush(c));
    }

    /** Notes do not change claim state, so they intentionally skip the version check. */
    @Transactional
    public EventView addNote(long id, NoteRequest req, String actor) {
        Claim c = load(id);
        ClaimEvent e = events.save(ClaimEvent.of(c, EventType.NOTE, req.text().trim(), actor));
        return new EventView(e.getId(), e.getEventType(), null, null, e.getNote(), e.getActor(), e.getCreatedAt());
    }

    // ---------- helpers ----------

    Claim load(long id) {
        return claims.findWithDetailsById(id).orElseThrow(() -> new NotFoundException("Claim", id));
    }

    private void ensureExists(long id) {
        if (!claims.existsById(id)) throw new NotFoundException("Claim", id);
    }

    private static void checkVersion(Claim c, long expected) {
        if (c.getVersion() != expected) throw new StaleClaimException(expected, c.getVersion());
    }

    private static void requireOpenForFinancials(Claim c) {
        if (!c.getStatus().carriesExposure()) {
            throw new BusinessRuleException("Financials cannot be changed on a " + c.getStatus() + " claim.");
        }
    }

    private Instant slaCutoff() {
        return clock.instant().minus(Duration.ofDays(props.slaDays()));
    }

    private long ageDays(Claim c) {
        return Math.max(0, Duration.between(c.getReportedAt(), clock.instant()).toDays());
    }

    private boolean slaBreached(Claim c) {
        return c.getStatus().isSlaTracked() && c.getReportedAt().isBefore(slaCutoff());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private ClaimSummary toSummary(Claim c) {
        return new ClaimSummary(c.getId(), c.getClaimNumber(), c.getClaimType(), c.getStatus(), c.getPriority(),
                c.getMarket(), c.getClaimant().getFullName(), c.getAdjuster().getName(), c.getCurrency(),
                c.getReserveAmount(), c.getPaidAmount(), c.outstanding(),
                ageDays(c), slaBreached(c), c.getReportedAt(), c.getUpdatedAt(), c.getVersion());
    }

    private ClaimDetail toDetail(Claim c) {
        Policy p = c.getPolicy();
        Claimant cl = c.getClaimant();
        return new ClaimDetail(c.getId(), c.getClaimNumber(), c.getClaimType(), c.getStatus(), c.getPriority(),
                c.getMarket(), c.getCurrency(), c.getDescription(), c.getLossDate(), c.getReportedAt(),
                c.getUpdatedAt(),
                new ClaimantInfo(cl.getId(), cl.getFullName(), cl.getEmail(), cl.getPhone()),
                new PolicyInfo(p.getPolicyNumber(), p.getProductType(), p.getCoverageLimit(), p.getDeductible(),
                        p.getStartDate(), p.getEndDate()),
                c.getAdjuster().getId(), c.getAdjuster().getName(),
                c.getReserveAmount(), c.getPaidAmount(), c.outstanding(),
                ageDays(c), slaBreached(c), c.getStatus().allowedTargets(), c.getVersion());
    }
}
