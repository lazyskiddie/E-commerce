package com.ecom.AgentService.tools;

// Returned to the model instead of throwing, so it can explain the problem in plain words
public record ToolError(String error) {
}
