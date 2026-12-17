package com.salon.media;

import java.util.Collection;

/**
 * Private object storage for photos and generated images (S3 in production, SeaweedFS locally).
 * Browsers never get permanent links: reads go through short-lived presigned URLs.
 */
public interface ObjectStorage {

    void put(String key, byte[] bytes, String contentType);

    byte[] get(String key);

    void delete(Collection<String> keys);

    /** A short-lived URL the browser can load the object from. */
    String presignedGetUrl(String key);
}
