package com.ecom.AgentService.api;

import com.ecom.AgentService.agent.ProductAgent;
import com.ecom.AgentService.ratelimit.UserRateLimiter;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    // same header the other services use. Restricted characters keep the "userId:conversationId" key unambiguous.
    private static final Pattern USER_ID = Pattern.compile("[A-Za-z0-9._@-]{1,64}");

    private final ProductAgent agent;
    private final UserRateLimiter rateLimiter;

    public AgentController(ProductAgent agent, UserRateLimiter rateLimiter) {
        this.agent = agent;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestHeader("X-User-ID") String userId,
                                             @Valid @RequestBody ChatRequest request) {
        if (!USER_ID.matcher(userId).matches()) {
            throw new InvalidRequestException("X-User-ID is not valid");
        }
        if (!rateLimiter.tryAcquire(userId)) {
            throw new RateLimitExceededException();
        }
        String conversationId = request.conversationId() == null ? "default" : request.conversationId();
        String answer = agent.ask(userId + ":" + conversationId, request.message().trim());
        return ResponseEntity.ok(new ChatResponse(answer, conversationId));
    }
}

