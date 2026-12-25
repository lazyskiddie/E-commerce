package com.ecom.AgentService.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

// Fixed-window limit per user (default 20 questions per minute). Every question is a paid OpenAI call, so a loop or a malicious
// client must not be able to run up the bill. In memory = per instance; with several instances put the limit in a gateway or Redis.
@Component
public class UserRateLimiter {

    private record Window(long minute, int count) {
    }

    private final int perMinute;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public UserRateLimiter(@Value("${agent.rate-limit.per-minute:20}") int perMinute) {
        this.perMinute = perMinute;
    }

    public boolean tryAcquire(String userId) {
        long minute = System.currentTimeMillis() / 60_000;
        if (windows.size() > 10_000) {                       // keep the map from growing forever
            windows.values().removeIf(w -> w.minute() < minute);
        }
        boolean[] allowed = {false};
        windows.compute(userId, (key, w) -> {                // compute() is atomic per key
            if (w == null || w.minute() < minute) {
                allowed[0] = true;
                return new Window(minute, 1);
            }
            if (w.count() < perMinute) {
                allowed[0] = true;
                return new Window(minute, w.count() + 1);
            }
            return w;
        });
        return allowed[0];
    }
}
