package com.ehp.backend.documents.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileSystemPrivateDocumentStorageTest {
    @TempDir
    Path tempDirectory;

    @Test
    void rejectsRelativeStorageRoot() {
        assertThrows(IllegalArgumentException.class,
                () -> new FileSystemPrivateDocumentStorage("private-medical-documents"));
    }

    @Test
    void rejectsStorageRootInsideGitRepository() {
        Path repositoryRoot = FileSystemPrivateDocumentStorage.findRepositoryRoot()
                .orElseThrow(() -> new AssertionError("Test must run from a Git checkout."));
        Path unsafeRoot = repositoryRoot.resolve("private-medical-documents-test");

        assertThrows(IllegalArgumentException.class,
                () -> new FileSystemPrivateDocumentStorage(unsafeRoot.toString()));
    }

    @Test
    void storesAndDeletesWithOpaqueKeyUnderPrivateRoot() throws Exception {
        FileSystemPrivateDocumentStorage storage = new FileSystemPrivateDocumentStorage(tempDirectory.toString());
        byte[] content = new byte[]{1, 2, 3};
        String key = storage.store(content, ".png");
        Path storedPath = storage.resolve(key);

        assertTrue(storedPath.startsWith(tempDirectory.toAbsolutePath().normalize()));
        assertArrayEquals(content, java.nio.file.Files.readAllBytes(storedPath));
        storage.delete(key);
        assertFalse(java.nio.file.Files.exists(storedPath));
    }

    @Test
    void rejectsPathTraversalAndUnknownExtensions() {
        FileSystemPrivateDocumentStorage storage = new FileSystemPrivateDocumentStorage(tempDirectory.toString());
        assertThrows(IllegalArgumentException.class, () -> storage.resolve("..\\outside.pdf"));
        assertThrows(IllegalArgumentException.class, () -> storage.resolve("00000000-0000-0000-0000-000000000000.exe"));
    }
}
