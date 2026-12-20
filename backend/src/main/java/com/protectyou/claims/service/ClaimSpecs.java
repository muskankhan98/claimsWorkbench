package com.protectyou.claims.service;

import com.protectyou.claims.domain.Claim;
import com.protectyou.claims.domain.ClaimStatus;
import com.protectyou.claims.domain.ClaimType;
import com.protectyou.claims.domain.Priority;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Composable filters for the caseload list. Null arguments are ignored. */
public final class ClaimSpecs {
    private ClaimSpecs() {}

    public static Specification<Claim> filter(Long adjusterId, List<ClaimStatus> statuses, ClaimType type,
                                              Priority priority, String market, String search,
                                              Instant overdueCutoff) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (adjusterId != null) ps.add(cb.equal(root.get("adjuster").get("id"), adjusterId));
            if (statuses != null && !statuses.isEmpty()) ps.add(root.get("status").in(statuses));
            if (type != null) ps.add(cb.equal(root.get("claimType"), type));
            if (priority != null) ps.add(cb.equal(root.get("priority"), priority));
            if (market != null && !market.isBlank()) ps.add(cb.equal(root.get("market"), market.toUpperCase(Locale.ROOT)));
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                var claimant = root.join("claimant", JoinType.INNER);
                ps.add(cb.or(
                        cb.like(cb.lower(root.get("claimNumber")), like),
                        cb.like(cb.lower(claimant.get("fullName")), like)));
            }
            if (overdueCutoff != null) {
                ps.add(root.get("status").in(ClaimStatus.SLA_STATUSES));
                ps.add(cb.lessThan(root.get("reportedAt"), overdueCutoff));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
