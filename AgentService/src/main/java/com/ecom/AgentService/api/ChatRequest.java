package com.ecom.AgentService.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        // length cap = cost cap and a limit on prompt-injection payloads
        @NotBlank(message = "message is required")
        @Size(max = 1000, message = "message must be at most 1000 characters")
        String message,

        // optional: lets one user keep several separate conversations
        @Pattern(regexp = "[A-Za-z0-9_-]{1,40}", message = "conversationId may contain letters, digits, '_' and '-' (max 40)")
        String conversationId) {
}
