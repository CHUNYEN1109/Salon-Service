package com.salon.ai.recommendation;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RecommendationController {

    private final RecommendationService service;

    public RecommendationController(RecommendationService service) {
        this.service = service;
    }

    /**
     * Asks Claude for style ideas from one of the client's photos. Answers 202 with status PENDING;
     * poll {@code GET /api/recommendations/{id}}. 409 without photo consent, 429 when the monthly limit is used.
     */
    @PostMapping("/clients/{clientId}/recommendations")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RecommendationResponse start(@PathVariable UUID clientId, @Valid @RequestBody RecommendationRequest request) {
        return service.start(clientId, request);
    }

    /** The client's most recent style-idea requests, newest first. */
    @GetMapping("/clients/{clientId}/recommendations")
    public List<RecommendationResponse> recent(@PathVariable UUID clientId) {
        return service.recentForClient(clientId);
    }

    @GetMapping("/recommendations/{id}")
    public RecommendationResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/recommended-styles/{id}/choose")
    public RecommendationResponse choose(@PathVariable UUID id) {
        return service.choose(id);
    }

    @PostMapping("/recommended-styles/{id}/preview")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RecommendationResponse regeneratePreview(@PathVariable UUID id) {
        return service.regeneratePreview(id);
    }
}
