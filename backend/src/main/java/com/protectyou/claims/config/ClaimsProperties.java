package com.protectyou.claims.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "claims")
public record ClaimsProperties(
        int slaDays,
        String storageDir,
        long dispatchIntervalMs,
        int maxDeliveryAttempts,
        double simulatedFailureRate,
        boolean seedDemoData,
        String allowedOrigins) {}
