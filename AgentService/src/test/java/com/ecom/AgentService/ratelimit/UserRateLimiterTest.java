package com.ecom.AgentService.ratelimit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserRateLimiterTest {

    @Test
    void blocksAfterTheLimitAndIsPerUser() {
        UserRateLimiter limiter = new UserRateLimiter(3);
        for (int i = 0; i < 3; i++) {
            assertTrue(limiter.tryAcquire("alice"));
        }
        assertFalse(limiter.tryAcquire("alice"));   // 4th question in the same minute
        assertTrue(limiter.tryAcquire("bob"));      // other users are not affected
    }
}
