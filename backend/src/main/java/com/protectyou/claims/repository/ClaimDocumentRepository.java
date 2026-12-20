package com.protectyou.claims.repository;

import com.protectyou.claims.domain.ClaimDocument;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {
    List<ClaimDocument> findByClaimIdOrderByUploadedAtDesc(Long claimId);
}
