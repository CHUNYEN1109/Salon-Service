package com.salon.visit;

import com.salon.common.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class VisitController {

    private final VisitService visitService;

    public VisitController(VisitService visitService) {
        this.visitService = visitService;
    }

    /** The client's visits, newest first, a page at a time. */
    @GetMapping("/clients/{clientId}/visits")
    public PageResponse<VisitResponse> list(@PathVariable UUID clientId, @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit) {
        return visitService.list(clientId, cursor, limit);
    }

    @PostMapping("/clients/{clientId}/visits")
    @ResponseStatus(HttpStatus.CREATED)
    public VisitResponse create(@PathVariable UUID clientId, @Valid @RequestBody VisitRequest request) {
        return visitService.create(clientId, request);
    }

    @PutMapping("/visits/{id}")
    public VisitResponse update(@PathVariable UUID id, @Valid @RequestBody VisitRequest request) {
        return visitService.update(id, request);
    }

    @DeleteMapping("/visits/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        visitService.delete(id);
    }
}
