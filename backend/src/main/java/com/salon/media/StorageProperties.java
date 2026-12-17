package com.salon.media;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param bucket        bucket holding all salons' objects (keys are prefixed with the salon id)
 * @param endpoint      S3-compatible endpoint; {@code null} for AWS S3
 * @param accessKey     static credentials for local S3-compatible storage; blank uses the AWS default chain
 * @param pathStyle     path-style URLs (needed by SeaweedFS)
 * @param presignTtl    lifetime of presigned read URLs
 * @param createBucket  create the bucket at first use (local development only)
 */
@ConfigurationProperties("storage")
public record StorageProperties(String bucket, String region, URI endpoint, String accessKey, String secretKey,
        boolean pathStyle, Duration presignTtl, boolean createBucket) {

    public StorageProperties {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalArgumentException("storage.bucket must be set");
        }
        if (region == null || region.isBlank()) {
            region = "us-east-1";
        }
        if (endpoint != null && endpoint.toString().isBlank()) {
            endpoint = null;
        }
        if (presignTtl == null) {
            presignTtl = Duration.ofMinutes(15);
        }
    }

    boolean hasStaticCredentials() {
        return accessKey != null && !accessKey.isBlank();
    }
}
