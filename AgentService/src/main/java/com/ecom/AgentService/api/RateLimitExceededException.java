package com.ecom.AgentService.api;

public class RateLimitExceededException extends RuntimeException {
    public RateLimitExceededException() {
        super("Too many questions, please wait a minute");
    }
}

