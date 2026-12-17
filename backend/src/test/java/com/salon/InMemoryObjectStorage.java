package com.salon;

import com.salon.media.ObjectStorage;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Test double for S3: keeps objects in memory and "presigns" with a fake URL. */
public class InMemoryObjectStorage implements ObjectStorage {

    public final Map<String, byte[]> objects = new ConcurrentHashMap<>();

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        objects.put(key, bytes);
    }

    @Override
    public byte[] get(String key) {
        byte[] bytes = objects.get(key);
        if (bytes == null) {
            throw new IllegalStateException("No object " + key);
        }
        return bytes;
    }

    @Override
    public void delete(Collection<String> keys) {
        keys.forEach(objects::remove);
    }

    @Override
    public String presignedGetUrl(String key) {
        return "https://storage.test/" + key + "?signed";
    }
}
