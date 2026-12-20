package com.protectyou.claims.repository;

import com.protectyou.claims.domain.Claim;
import com.protectyou.claims.domain.ClaimStatus;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.query.Param;

public interface ClaimRepository extends JpaRepository<Claim, Long>, JpaSpecificationExecutor<Claim> {

    /** Overrides the lazy defaults so the list view is one query, not N+1. */
    @Override
    @EntityGraph(attributePaths = {"claimant", "adjuster", "policy"})
    Page<Claim> findAll(Specification<Claim> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"claimant", "adjuster", "policy"})
    Optional<Claim> findWithDetailsById(Long id);

    interface ExposureRow {
        String getMarket();
        String getCurrency();
        long getOpenClaims();
        BigDecimal getReserve();
        BigDecimal getPaid();
    }

    /** Exposure is grouped by market and currency: amounts in different currencies must never be summed. */
    @Query("select c.market as market, c.currency as currency, count(c) as openClaims, " +
           "sum(c.reserveAmount) as reserve, sum(c.paidAmount) as paid " +
           "from Claim c where c.status in :statuses group by c.market, c.currency order by c.market")
    List<ExposureRow> exposure(@Param("statuses") Collection<ClaimStatus> statuses);

    @Query("select c.market as market, c.currency as currency, count(c) as openClaims, " +
           "sum(c.reserveAmount) as reserve, sum(c.paidAmount) as paid " +
           "from Claim c where c.status in :statuses and c.adjuster.id = :adjusterId " +
           "group by c.market, c.currency order by c.market")
    List<ExposureRow> exposureForAdjuster(@Param("statuses") Collection<ClaimStatus> statuses,
                                          @Param("adjusterId") Long adjusterId);

    interface StatusCount {
        ClaimStatus getStatus();
        long getCnt();
    }

    @Query("select c.status as status, count(c) as cnt from Claim c group by c.status")
    List<StatusCount> countByStatus();

    @Query("select c.status as status, count(c) as cnt from Claim c " +
           "where c.adjuster.id = :adjusterId group by c.status")
    List<StatusCount> countByStatusForAdjuster(@Param("adjusterId") Long adjusterId);
}
