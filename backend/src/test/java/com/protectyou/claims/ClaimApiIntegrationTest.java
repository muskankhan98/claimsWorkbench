package com.protectyou.claims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.protectyou.claims.domain.*;
import com.protectyou.claims.repository.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** End-to-end through the HTTP contract against a real schema (Flyway migrations on H2 in PostgreSQL mode). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClaimApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ClaimRepository claims;
    @Autowired ClaimEventRepository events;
    @Autowired ClaimDocumentRepository documents;
    @Autowired RepairerMessageRepository messages;
    @Autowired AdjusterRepository adjusters;
    @Autowired RepairerRepository repairers;
    @Autowired PolicyRepository policies;
    @Autowired ClaimantRepository claimants;

    Adjuster adjuster;
    int seq;

    @BeforeEach
    void clean() {
        messages.deleteAll();
        documents.deleteAll();
        events.deleteAll();
        claims.deleteAll();
        adjuster = adjusters.save(new Adjuster("Test Adjuster", "t" + System.nanoTime() + "@x.example"));
    }

    Claim claim(ClaimStatus status, String market, String currency, String reserve, String paid, int ageDays) {
        seq++;
        Policy p = new Policy();
        p.setPolicyNumber("P-" + System.nanoTime() + "-" + seq);
        p.setProductType("MOTOR_COMPREHENSIVE");
        p.setMarket(market);
        p.setCurrency(currency);
        p.setCoverageLimit(new BigDecimal("50000.00"));
        p.setDeductible(new BigDecimal("500.00"));
        p.setStartDate(LocalDate.now().minusMonths(6));
        p.setEndDate(LocalDate.now().plusMonths(6));
        policies.save(p);

        Claim c = new Claim();
        c.setClaimNumber("T-" + System.nanoTime() + "-" + seq);
        c.setClaimType(ClaimType.MOTOR);
        c.setStatus(status);
        c.setPriority(Priority.MEDIUM);
        c.setMarket(market);
        c.setCurrency(currency);
        c.setPolicy(p);
        c.setClaimant(claimants.save(new Claimant("Claimant " + seq, "c@x.example", "123")));
        c.setAdjuster(adjuster);
        c.setDescription("Test claim");
        c.setLossDate(LocalDate.now().minusDays(ageDays + 1));
        c.setReportedAt(Instant.now().minus(ageDays, ChronoUnit.DAYS));
        c.setReserveAmount(new BigDecimal(reserve));
        c.setPaidAmount(new BigDecimal(paid));
        return claims.save(c);
    }

    JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString());
    }

    @Test
    void validTransitionBumpsVersionAndWritesAuditEvent() throws Exception {
        Claim c = claim(ClaimStatus.NEW, "US", "USD", "0.00", "0.00", 1);

        MvcResult r = mvc.perform(post("/api/claims/{id}/transitions", c.getId())
                        .header("X-Actor", "Test Adjuster")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":\"UNDER_REVIEW\",\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
                .andReturn();

        assertThat(body(r).get("version").asLong()).isGreaterThan(c.getVersion());
        assertThat(events.findByClaimIdOrderByCreatedAtDescIdDesc(c.getId()))
                .anySatisfy(e -> {
                    assertThat(e.getEventType()).isEqualTo(EventType.STATUS_CHANGE);
                    assertThat(e.getActor()).isEqualTo("Test Adjuster");
                });
    }

    @Test
    void illegalTransitionIs422() throws Exception {
        Claim c = claim(ClaimStatus.NEW, "US", "USD", "0.00", "0.00", 1);
        mvc.perform(post("/api/claims/{id}/transitions", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":\"APPROVED\",\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
    }

    @Test
    void staleVersionIs409AndNothingIsWritten() throws Exception {
        Claim c = claim(ClaimStatus.NEW, "US", "USD", "0.00", "0.00", 1);
        mvc.perform(post("/api/claims/{id}/transitions", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":\"UNDER_REVIEW\",\"expectedVersion\":" + (c.getVersion() + 5) + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));

        assertThat(claims.findById(c.getId()).orElseThrow().getStatus()).isEqualTo(ClaimStatus.NEW);
    }

    @Test
    void denyRequiresANote() throws Exception {
        Claim c = claim(ClaimStatus.UNDER_REVIEW, "US", "USD", "1000.00", "0.00", 1);
        mvc.perform(post("/api/claims/{id}/transitions", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":\"DENIED\",\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }

    @Test
    void cannotCloseWithOutstandingReserve() throws Exception {
        Claim c = claim(ClaimStatus.SETTLED, "US", "USD", "1000.00", "400.00", 3);
        mvc.perform(post("/api/claims/{id}/transitions", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":\"CLOSED\",\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("outstanding reserve")));
    }

    @Test
    void reserveCannotExceedCoverageLimitOrDropBelowPaid() throws Exception {
        Claim c = claim(ClaimStatus.APPROVED, "US", "USD", "2000.00", "1500.00", 3);

        mvc.perform(put("/api/claims/{id}/reserve", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":60000,\"reason\":\"too high\",\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(put("/api/claims/{id}/reserve", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1000,\"reason\":\"below paid\",\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(put("/api/claims/{id}/reserve", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":5000,\"reason\":\"re-estimate after inspection\",\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reserve").value(5000.0))
                .andExpect(jsonPath("$.outstanding").value(3500.0));
    }

    @Test
    void paymentCannotExceedOutstandingReserve() throws Exception {
        Claim c = claim(ClaimStatus.APPROVED, "US", "USD", "1000.00", "900.00", 3);
        mvc.perform(post("/api/claims/{id}/payments", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":200,\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/claims/{id}/payments", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100,\"expectedVersion\":" + c.getVersion() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outstanding").value(0.0));
    }

    @Test
    void exposureIsGroupedByCurrencyAndExcludesClosedAndDenied() throws Exception {
        claim(ClaimStatus.APPROVED, "US", "USD", "1000.00", "100.00", 2);
        claim(ClaimStatus.UNDER_REVIEW, "US", "USD", "500.00", "0.00", 2);
        claim(ClaimStatus.APPROVED, "GB", "GBP", "700.00", "200.00", 2);
        claim(ClaimStatus.CLOSED, "US", "USD", "9999.00", "9999.00", 2);
        claim(ClaimStatus.DENIED, "US", "USD", "0.00", "0.00", 2);

        mvc.perform(get("/api/exposure").param("adjusterId", adjuster.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.currency=='USD')].outstanding").value(1400.0))
                .andExpect(jsonPath("$[?(@.currency=='USD')].openClaims").value(2))
                .andExpect(jsonPath("$[?(@.currency=='GBP')].outstanding").value(500.0));
    }

    @Test
    void caseloadFlagsOnlyOpenClaimsPastSla() throws Exception {
        claim(ClaimStatus.UNDER_REVIEW, "US", "USD", "100.00", "0.00", 15);   // overdue
        claim(ClaimStatus.UNDER_REVIEW, "US", "USD", "100.00", "0.00", 2);    // fine
        claim(ClaimStatus.APPROVED, "US", "USD", "100.00", "0.00", 30);       // old but not SLA-tracked

        mvc.perform(get("/api/claims").param("adjusterId", adjuster.getId().toString()).param("overdue", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].slaBreached").value(true));

        mvc.perform(get("/api/caseload/summary").param("adjusterId", adjuster.getId().toString()))
                .andExpect(jsonPath("$.overdueClaims").value(1))
                .andExpect(jsonPath("$.openClaims").value(3));
    }

    @Test
    void searchFiltersAndPaginates() throws Exception {
        for (int i = 0; i < 5; i++) claim(ClaimStatus.NEW, "US", "USD", "0.00", "0.00", 1);
        claim(ClaimStatus.APPROVED, "US", "USD", "10.00", "0.00", 1);

        mvc.perform(get("/api/claims").param("adjusterId", adjuster.getId().toString())
                        .param("status", "NEW").param("size", "2"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        mvc.perform(get("/api/claims").param("sortBy", "password"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownClaimIs404ProblemJson() throws Exception {
        mvc.perform(get("/api/claims/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void messageIsAcceptedAsPendingAndMustMatchClaimMarket() throws Exception {
        Claim c = claim(ClaimStatus.APPROVED, "US", "USD", "100.00", "0.00", 1);
        Repairer us = repairers.save(new Repairer("US Repairer", "US", "r@x.example"));
        Repairer de = repairers.save(new Repairer("DE Repairer", "DE", "r@x.example"));

        mvc.perform(post("/api/claims/{id}/messages", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"repairerId\":" + us.getId() + ",\"body\":\"Please send a quote\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mvc.perform(post("/api/claims/{id}/messages", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"repairerId\":" + de.getId() + ",\"body\":\"wrong market\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void uploadRejectsDisallowedTypesAndStoresAllowedOnes() throws Exception {
        Claim c = claim(ClaimStatus.NEW, "US", "USD", "0.00", "0.00", 1);

        mvc.perform(multipart("/api/claims/{id}/documents", c.getId())
                        .file(new MockMultipartFile("file", "evil.exe", "application/x-msdownload", new byte[]{1, 2})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UPLOAD"));

        MvcResult ok = mvc.perform(multipart("/api/claims/{id}/documents", c.getId())
                        .file(new MockMultipartFile("file", "photo.png", "image/png", new byte[]{1, 2, 3})))
                .andExpect(status().isCreated())
                .andReturn();

        long docId = body(ok).get("id").asLong();
        mvc.perform(get("/api/documents/{id}/content", docId))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[]{1, 2, 3}));
    }

    @Test
    void validationErrorsListFields() throws Exception {
        Claim c = claim(ClaimStatus.NEW, "US", "USD", "0.00", "0.00", 1);
        mvc.perform(post("/api/claims/{id}/notes", c.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.text").exists());
    }
}
