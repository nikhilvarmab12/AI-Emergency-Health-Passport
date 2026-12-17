package com.ehp.backend.documents.service;

import java.io.IOException;
import java.nio.file.Path;

public interface PrivateDocumentStorage {
    String store(byte[] content, String extension) throws IOException;
    Path resolve(String storageKey);
    void delete(String storageKey) throws IOException;
}
