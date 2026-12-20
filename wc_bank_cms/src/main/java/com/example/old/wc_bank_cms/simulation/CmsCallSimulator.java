package com.example.old.wc_bank_cms.simulation;

import com.example.old.wc_bank_cms.config.CmsProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class CmsCallSimulator {

    private final CmsProperties properties;
    private final AtomicLong counter = new AtomicLong();

    public CmsCallSimulator(CmsProperties properties) {
        this.properties = properties;
    }

    public boolean shouldTimeout() {
        return counter.incrementAndGet() % 10 == 0;
    }

    public Duration nextLatency() {
        long minMs = properties.latencyMin().toMillis();
        long maxMs = properties.latencyMax().toMillis();
        long pickedMs = minMs == maxMs ? minMs : ThreadLocalRandom.current().nextLong(minMs, maxMs + 1);
        return Duration.ofMillis(pickedMs);
    }

    public void reset() {
        counter.set(0);
    }
}
