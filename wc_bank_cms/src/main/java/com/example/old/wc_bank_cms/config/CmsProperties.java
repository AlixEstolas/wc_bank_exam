package com.example.old.wc_bank_cms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.bind.Name;

import java.time.Duration;

@ConfigurationProperties(prefix = "cms")
public record CmsProperties(
        @DefaultValue("10s") Duration changeEffectDelay,
        @Name("latency.min") @DefaultValue("1s") Duration latencyMin,
        @Name("latency.max") @DefaultValue("2500ms") Duration latencyMax) {

    private static final Duration MAX_CHANGE_EFFECT_DELAY = Duration.ofSeconds(60);
    private static final Duration MAX_LATENCY = Duration.ofMillis(3000);

    public CmsProperties {
        if (changeEffectDelay == null
                || changeEffectDelay.compareTo(Duration.ZERO) <= 0
                || changeEffectDelay.compareTo(MAX_CHANGE_EFFECT_DELAY) > 0) {
            throw new IllegalArgumentException(
                    "cms.change-effect-delay must be greater than 0s and at most 60s, got " + changeEffectDelay);
        }
        if (latencyMin == null || latencyMin.isNegative()) {
            throw new IllegalArgumentException(
                    "cms.latency.min must be at least 0s, got " + latencyMin);
        }
        if (latencyMax == null
                || latencyMax.compareTo(latencyMin) < 0
                || latencyMax.compareTo(MAX_LATENCY) > 0) {
            throw new IllegalArgumentException(
                    "cms.latency.max must be at least cms.latency.min and at most 3000ms, got " + latencyMax);
        }
    }
}
