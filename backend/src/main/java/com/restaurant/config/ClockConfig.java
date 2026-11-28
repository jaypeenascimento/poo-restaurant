package com.restaurant.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Provides an injectable {@link Clock} so services can pass {@code LocalDateTime.now(clock)}
 * into domain methods (such as {@code order.calculateCancellationFee(now)}) and integration
 * tests can simulate time progression (e.g. delayed delivery in RN04) without domain setters.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
