package com.salon.media;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Component
@EnableConfigurationProperties(StorageProperties.class)
class S3ObjectStorage implements ObjectStorage {

    private final StorageProperties props;
    private final S3Client s3;
    private final S3Presigner presigner;
    private final AtomicBoolean bucketChecked = new AtomicBoolean();

    S3ObjectStorage(StorageProperties props) {
        this.props = props;
        AwsCredentialsProvider credentials = props.hasStaticCredentials()
            ? StaticCredentialsProvider.create(AwsBasicCredentials.create(props.accessKey(), props.secretKey()))
            : DefaultCredentialsProvider.builder().build();
        S3Configuration s3Config = S3Configuration.builder().pathStyleAccessEnabled(props.pathStyle()).build();
        var client = S3Client.builder().region(Region.of(props.region())).credentialsProvider(credentials)
            .serviceConfiguration(s3Config);
        var presign = S3Presigner.builder().region(Region.of(props.region())).credentialsProvider(credentials)
            .serviceConfiguration(s3Config);
        if (props.endpoint() != null) {
            client.endpointOverride(props.endpoint());
            presign.endpointOverride(props.endpoint());
        }
        this.s3 = client.build();
        this.presigner = presign.build();
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        ensureBucket();
        s3.putObject(b -> b.bucket(props.bucket()).key(key).contentType(contentType), RequestBody.fromBytes(bytes));
    }

    @Override
    public byte[] get(String key) {
        return s3.getObjectAsBytes(b -> b.bucket(props.bucket()).key(key)).asByteArray();
    }

    @Override
    public void delete(Collection<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        var ids = keys.stream().map(k -> ObjectIdentifier.builder().key(k).build()).toList();
        // DeleteObjects takes at most 1000 keys per call.
        for (int i = 0; i < ids.size(); i += 1000) {
            var batch = ids.subList(i, Math.min(i + 1000, ids.size()));
            s3.deleteObjects(b -> b.bucket(props.bucket()).delete(Delete.builder().objects(batch).quiet(true).build()));
        }
    }

    @Override
    public String presignedGetUrl(String key) {
        return presigner.presignGetObject(b -> b.signatureDuration(props.presignTtl())
            .getObjectRequest(r -> r.bucket(props.bucket()).key(key))).url().toString();
    }

    private void ensureBucket() {
        if (!props.createBucket() || bucketChecked.get()) {
            return;
        }
        try {
            s3.headBucket(b -> b.bucket(props.bucket()));
        } catch (NoSuchBucketException e) {
            s3.createBucket(b -> b.bucket(props.bucket()));
        }
        bucketChecked.set(true);
    }
}
