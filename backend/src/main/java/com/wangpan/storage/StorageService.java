package com.wangpan.storage;

import java.io.InputStream;

public interface StorageService {

    String store(InputStream in, String relativePath);

    InputStream open(String relativePath);

    void delete(String relativePath);

    boolean exists(String relativePath);

    long sizeOf(String relativePath);
}

