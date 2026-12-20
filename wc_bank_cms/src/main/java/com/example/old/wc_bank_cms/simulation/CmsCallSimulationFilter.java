package com.example.old.wc_bank_cms.simulation;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Component
public class CmsCallSimulationFilter extends OncePerRequestFilter {

    private final CmsCallSimulator simulator;

    public CmsCallSimulationFilter(CmsCallSimulator simulator) {
        this.simulator = simulator;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        boolean timeout = simulator.shouldTimeout();
        Duration latency = simulator.nextLatency();
        try {
            Thread.sleep(latency.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (timeout) {
            AsyncContext asyncContext = request.startAsync();
            asyncContext.setTimeout(0);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
