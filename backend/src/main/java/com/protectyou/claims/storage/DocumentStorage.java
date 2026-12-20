package com.protectyou.claims.storage;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.Resource;

/** Binary store for claim documents. Local disk today; S3/Blob would implement the same port. */
public interface DocumentStorage {
    void store(String key, InputStream content) throws IOException;

    Resource load(String key);

    /** Best-effort removal, used to compensate when the database write fails after the file was stored. */
    void deleteQuietly(String key);
}
