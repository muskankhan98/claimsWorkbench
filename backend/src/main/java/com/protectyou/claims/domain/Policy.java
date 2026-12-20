package com.protectyou.claims.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "policy")
@Getter @Setter @NoArgsConstructor
public class Policy {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String policyNumber;
    private String productType;
    private String market;
    private String currency;
    private BigDecimal coverageLimit;
    private BigDecimal deductible;
    private LocalDate startDate;
    private LocalDate endDate;
}
