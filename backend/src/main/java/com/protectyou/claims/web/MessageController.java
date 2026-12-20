package com.protectyou.claims.web;

import static com.protectyou.claims.web.Dtos.*;

import com.protectyou.claims.service.MessageService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class MessageController {

    private final MessageService service;

    public MessageController(MessageService service) {
        this.service = service;
    }

    @GetMapping("/claims/{claimId}/messages")
    public List<MessageView> list(@PathVariable long claimId) {
        return service.list(claimId);
    }

    /** 202: accepted for asynchronous delivery. Poll the list for SENT/FAILED. */
    @PostMapping("/claims/{claimId}/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MessageView send(@PathVariable long claimId, @Valid @RequestBody MessageRequest req,
                            @RequestHeader(value = ClaimController.ACTOR_HEADER, defaultValue = "unknown") String actor) {
        return service.queue(claimId, req, actor);
    }

    @PostMapping("/messages/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MessageView retry(@PathVariable long id) {
        return service.retry(id);
    }
}
