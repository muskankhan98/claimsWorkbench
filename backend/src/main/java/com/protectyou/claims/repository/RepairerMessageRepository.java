package com.protectyou.claims.repository;

import com.protectyou.claims.domain.MessageStatus;
import com.protectyou.claims.domain.RepairerMessage;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RepairerMessageRepository extends JpaRepository<RepairerMessage, Long> {

    @Query("select m from RepairerMessage m join fetch m.repairer join fetch m.claim " +
           "where m.claim.id = :claimId order by m.createdAt desc, m.id desc")
    List<RepairerMessage> findForClaim(@Param("claimId") Long claimId);

    /** Fetches everything the gateway needs so delivery can happen outside a transaction. */
    @Query("select m from RepairerMessage m join fetch m.repairer join fetch m.claim " +
           "where m.status = :status order by m.createdAt asc, m.id asc")
    List<RepairerMessage> findByStatusWithDetails(@Param("status") MessageStatus status, Pageable pageable);
}
