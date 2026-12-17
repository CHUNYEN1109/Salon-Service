package com.salon;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces S3 with {@link InMemoryObjectStorage} in full-context tests. */
@TestConfiguration(proxyBeanMethods = false)
public class TestStorageConfiguration {

    @Bean
    @Primary
    InMemoryObjectStorage inMemoryObjectStorage() {
        return new InMemoryObjectStorage();
    }
}
