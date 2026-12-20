package com.protectyou.claims.web;

import static com.protectyou.claims.web.Dtos.*;

import com.protectyou.claims.domain.ClaimDocument;
import com.protectyou.claims.service.DocumentService;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class DocumentController {

    private final DocumentService service;

    public DocumentController(DocumentService service) {
        this.service = service;
    }

    @GetMapping("/claims/{claimId}/documents")
    public List<DocumentView> list(@PathVariable long claimId) {
        return service.list(claimId);
    }

    @PostMapping(value = "/claims/{claimId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentView upload(@PathVariable long claimId, @RequestPart("file") MultipartFile file,
                               @RequestHeader(value = ClaimController.ACTOR_HEADER, defaultValue = "unknown") String actor) {
        return service.upload(claimId, file, actor);
    }

    @GetMapping("/documents/{id}/content")
    public ResponseEntity<Resource> download(@PathVariable long id) {
        ClaimDocument d = service.metadata(id);
        Resource body = service.content(d);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(d.getFileName()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(body);
    }
}
