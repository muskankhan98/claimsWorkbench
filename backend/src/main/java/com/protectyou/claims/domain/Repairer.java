package com.protectyou.claims.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "repairer")
@Getter @Setter @NoArgsConstructor
public class Repairer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String market;
    private String email;

    public Repairer(String name, String market, String email) {
        this.name = name;
        this.market = market;
        this.email = email;
    }
}
