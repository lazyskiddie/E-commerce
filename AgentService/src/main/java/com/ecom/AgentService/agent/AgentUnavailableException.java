package com.ecom.AgentService.agent;

public class AgentUnavailableException extends RuntimeException {
    public AgentUnavailableException(Throwable cause) {
        super("The assistant is temporarily unavailable", cause);
    }
}