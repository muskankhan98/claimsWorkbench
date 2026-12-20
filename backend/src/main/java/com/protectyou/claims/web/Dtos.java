package com.protectyou.claims.web;

import com.protectyou.claims.domain.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** API contract. Responses never expose JPA entities. */
public final class Dtos {
    private Dtos() {}

    // ---------- responses ----------

    public record Money(BigDecimal amount, String currency) {}

    public record ClaimSummary(
            Long id, String claimNumber, ClaimType type, ClaimStatus status, Priority priority,
            String market, String claimantName, String adjusterName, String currency,
            BigDecimal reserve, BigDecimal paid, BigDecimal outstanding,
            long ageDays, boolean slaBreached, Instant reportedAt, Instant updatedAt, long version) {}

    public record PolicyInfo(String policyNumber, String productType, BigDecimal coverageLimit,
                             BigDecimal deductible, LocalDate startDate, LocalDate endDate) {}

    public record ClaimantInfo(Long id, String fullName, String email, String phone) {}

    public record ClaimDetail(
            Long id, String claimNumber, ClaimType type, ClaimStatus status, Priority priority,
            String market, String currency, String description, LocalDate lossDate, Instant reportedAt,
            Instant updatedAt, ClaimantInfo claimant, PolicyInfo policy,
            Long adjusterId, String adjusterName,
            BigDecimal reserve, BigDecimal paid, BigDecimal outstanding,
            long ageDays, boolean slaBreached,
            Set<ClaimStatus> allowedTransitions, long version) {}

    public record EventView(Long id, EventType type, ClaimStatus fromStatus, ClaimStatus toStatus,
                            String note, String actor, Instant createdAt) {}

    public record DocumentView(Long id, String fileName, String contentType, long sizeBytes,
                               String uploadedBy, Instant uploadedAt) {}

    public record MessageView(Long id, Long repairerId, String repairerName, String body, MessageStatus status,
                              int attempts, String lastError, String sentBy, Instant createdAt, Instant sentAt) {}

    public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {}

    public record ExposureLine(String market, String currency, long openClaims,
                               BigDecimal reserve, BigDecimal paid, BigDecimal outstanding) {}

    public record CaseloadSummary(Map<ClaimStatus, Long> byStatus, long openClaims, long overdueClaims, int slaDays) {}

    public record AdjusterView(Long id, String name, String email) {}

    public record RepairerView(Long id, String name, String market) {}

    // ---------- requests ----------

    public record TransitionRequest(
            @NotNull ClaimStatus target,
            @Size(max = 2000) String note,
            @NotNull Long expectedVersion) {}

    public record ReserveRequest(
            @NotNull @DecimalMin("0.00") BigDecimal amount,
            @NotBlank @Size(max = 2000) String reason,
            @NotNull Long expectedVersion) {}

    public record PaymentRequest(
            @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
            @Size(max = 2000) String note,
            @NotNull Long expectedVersion) {}

    public record NoteRequest(@NotBlank @Size(max = 2000) String text) {}

    public record MessageRequest(@NotNull Long repairerId, @NotBlank @Size(max = 4000) String body) {}
}
