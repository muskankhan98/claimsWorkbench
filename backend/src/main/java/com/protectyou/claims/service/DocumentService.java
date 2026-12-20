package com.protectyou.claims.service;

import static com.protectyou.claims.service.Exceptions.*;
import static com.protectyou.claims.web.Dtos.*;

import com.protectyou.claims.domain.*;
import com.protectyou.claims.repository.*;
import com.protectyou.claims.storage.DocumentStorage;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentService {

    static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf", "image/png", "image/jpeg",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final ClaimDocumentRepository documents;
    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final DocumentStorage storage;
    private final Clock clock;
    private final TransactionTemplate tx;

    public DocumentService(ClaimDocumentRepository documents, ClaimRepository claims, ClaimEventRepository events,
                           DocumentStorage storage, Clock clock, PlatformTransactionManager txManager) {
        this.documents = documents;
        this.claims = claims;
        this.events = events;
        this.storage = storage;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    /**
     * Partial-write handling: the file is stored first, then metadata is committed. If the DB write fails the
     * stored file is deleted, so we never expose metadata pointing at a missing file. A crash between the two steps
     * can orphan a file, which is harmless and reapable.
     */
    public DocumentView upload(long claimId, MultipartFile file, String actor) {
        if (file == null || file.isEmpty()) throw new InvalidUploadException("No file provided.");
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new InvalidUploadException("Unsupported file type. Allowed: PDF, PNG, JPEG, DOCX.");
        }
        if (!claims.existsById(claimId)) throw new NotFoundException("Claim", claimId);

        String key = UUID.randomUUID().toString();
        try (InputStream in = file.getInputStream()) {
            storage.store(key, in);
        } catch (IOException e) {
            throw new InvalidUploadException("Could not store the file, please try again.");
        }
        try {
            return tx.execute(status -> persist(claimId, file, key, actor));
        } catch (RuntimeException e) {
            storage.deleteQuietly(key);
            throw e;
        }
    }

    private DocumentView persist(long claimId, MultipartFile file, String key, String actor) {
        Claim claim = claims.getReferenceById(claimId);
        ClaimDocument d = new ClaimDocument();
        d.setClaim(claim);
        d.setFileName(sanitize(file.getOriginalFilename()));
        d.setContentType(file.getContentType());
        d.setSizeBytes(file.getSize());
        d.setStorageKey(key);
        d.setUploadedBy(actor);
        d.setUploadedAt(clock.instant());
        documents.save(d);
        events.save(ClaimEvent.of(claim, EventType.DOCUMENT_ADDED, d.getFileName(), actor));
        return toView(d);
    }

    @Transactional(readOnly = true)
    public List<DocumentView> list(long claimId) {
        if (!claims.existsById(claimId)) throw new NotFoundException("Claim", claimId);
        return documents.findByClaimIdOrderByUploadedAtDesc(claimId).stream().map(DocumentService::toView).toList();
    }

    @Transactional(readOnly = true)
    public ClaimDocument metadata(long documentId) {
        return documents.findById(documentId).orElseThrow(() -> new NotFoundException("Document", documentId));
    }

    public Resource content(ClaimDocument d) {
        Resource r = storage.load(d.getStorageKey());
        if (!r.exists()) throw new NotFoundException("Document content", d.getId());
        return r;
    }

    private static String sanitize(String name) {
        if (name == null || name.isBlank()) return "document";
        String base = name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "");
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }

    private static DocumentView toView(ClaimDocument d) {
        return new DocumentView(d.getId(), d.getFileName(), d.getContentType(), d.getSizeBytes(),
                d.getUploadedBy(), d.getUploadedAt());
    }
}
