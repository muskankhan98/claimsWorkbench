package com.protectyou.claims.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "adjuster")
@Getter @Setter @NoArgsConstructor
public class Adjuster {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String email;

    public Adjuster(String name, String email) {
        this.name = name;
        this.email = email;
    }
}
