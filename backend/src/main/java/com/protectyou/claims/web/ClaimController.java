package com.protectyou.claims.web;

import static com.protectyou.claims.web.Dtos.*;

import com.protectyou.claims.domain.ClaimStatus;
import com.protectyou.claims.domain.ClaimType;
import com.protectyou.claims.domain.Priority;
import com.protectyou.claims.service.ClaimService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ClaimController {

    static final String ACTOR_HEADER = "X-Actor";

    /** Public sort keys mapped to entity properties, so clients cannot sort on arbitrary columns. */
    private static final Map<String, String> SORTABLE = Map.of(
            "reportedAt", "reportedAt",
            "updatedAt", "updatedAt",
            "claimNumber", "claimNumber",
            "reserve", "reserveAmount");

    private final ClaimService service;

    public ClaimController(ClaimService service) {
        this.service = service;
    }

    @GetMapping("/claims")
    public PageResponse<ClaimSummary> search(
            @RequestParam(required = false) Long adjusterId,
            @RequestParam(required = false) List<ClaimStatus> status,
            @RequestParam(required = false) ClaimType type,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) String market,
            @RequestParam(required = false, name = "q") String search,
            @RequestParam(defaultValue = "false") boolean overdue,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "reportedAt") String sortBy,
            @RequestParam(defaultValue = "asc") String dir) {

        String property = SORTABLE.get(sortBy);
        if (property == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sortBy must be one of " + SORTABLE.keySet());
        }
        Sort sort = Sort.by("desc".equalsIgnoreCase(dir) ? Sort.Direction.DESC : Sort.Direction.ASC, property)
                .and(Sort.by("id"));
        var result = service.search(adjusterId, status, type, priority, market, search, overdue,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), sort));
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @GetMapping("/claims/{id}")
    public ClaimDetail get(@PathVariable long id) {
        return service.get(id);
    }

    @GetMapping("/claims/{id}/events")
    public List<EventView> events(@PathVariable long id) {
        return service.events(id);
    }

    @PostMapping("/claims/{id}/transitions")
    public ClaimDetail transition(@PathVariable long id, @Valid @RequestBody TransitionRequest req,
                                  @RequestHeader(value = ACTOR_HEADER, defaultValue = "unknown") String actor) {
        return service.transition(id, req, actor);
    }

    @PutMapping("/claims/{id}/reserve")
    public ClaimDetail setReserve(@PathVariable long id, @Valid @RequestBody ReserveRequest req,
                                  @RequestHeader(value = ACTOR_HEADER, defaultValue = "unknown") String actor) {
        return service.setReserve(id, req, actor);
    }

    @PostMapping("/claims/{id}/payments")
    public ClaimDetail pay(@PathVariable long id, @Valid @RequestBody PaymentRequest req,
                           @RequestHeader(value = ACTOR_HEADER, defaultValue = "unknown") String actor) {
        return service.recordPayment(id, req, actor);
    }

    @PostMapping("/claims/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public EventView note(@PathVariable long id, @Valid @RequestBody NoteRequest req,
                          @RequestHeader(value = ACTOR_HEADER, defaultValue = "unknown") String actor) {
        return service.addNote(id, req, actor);
    }

    @GetMapping("/caseload/summary")
    public CaseloadSummary caseload(@RequestParam(required = false) Long adjusterId) {
        return service.caseloadSummary(adjusterId);
    }

    @GetMapping("/exposure")
    public List<ExposureLine> exposure(@RequestParam(required = false) Long adjusterId) {
        return service.exposure(adjusterId);
    }
}
