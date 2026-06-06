package com.leadfix.common.ratelimit;

import java.time.Duration;

public record RateLimitRule(String name, int capacity, Duration refillPeriod) {
}
