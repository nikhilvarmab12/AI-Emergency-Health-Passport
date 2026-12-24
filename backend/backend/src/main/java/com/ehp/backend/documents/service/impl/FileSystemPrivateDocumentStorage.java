package com.ehp.backend.documents.service.impl;

import com.ehp.backend.documents.service.PrivateDocumentStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
public class FileSystemPrivateDocumentStorage implements PrivateDocumentStorage {
    private final Path root;

    public FileSystemPrivateDocumentStorage(
            @Value("${documents.storage-root}") String storageRoot) {
        this.root = validateStorageRoot(storageRoot);
    }

    private static Path validateStorageRoot(String storageRoot) {
        final Path configuredRoot;
        try {
            configuredRoot = Path.of(storageRoot);
        } catch (InvalidPathException ex) {
            throw new IllegalArgumentException("Invalid private document storage path.", ex);
        }
        if (!configuredRoot.isAbsolute()) {
            throw new IllegalArgumentException(
                    "Private document storage path must be absolute and outside the Git repository.");
        }

        Path normalizedRoot = configuredRoot.normalize();
        try {
            if (Files.exists(normalizedRoot, LinkOption.NOFOLLOW_LINKS)
                    && !Files.isDirectory(normalizedRoot)) {
                throw new IllegalArgumentException(
                        "Private document storage path must be a directory.");
            }
            Path resolvedRoot = resolveExistingAncestors(normalizedRoot);
            Optional<Path> repositoryRoot = findRepositoryRoot();
            if (repositoryRoot.isPresent() && resolvedRoot.startsWith(repositoryRoot.get())) {
                throw new IllegalArgumentException(
                        "Private document storage path must be outside the Git repository.");
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException(
                    "Could not verify the private document storage path.", ex);
        }
        return normalizedRoot;
    }

    private static Path resolveExistingAncestors(Path candidate) throws IOException {
        Path existingAncestor = candidate;
        while (existingAncestor != null && !Files.exists(existingAncestor)) {
            existingAncestor = existingAncestor.getParent();
        }
        if (existingAncestor == null) {
            return candidate;
        }
        return existingAncestor.toRealPath()
                .resolve(existingAncestor.relativize(candidate))
                .normalize();
    }

    static Optional<Path> findRepositoryRoot() {
        List<Path> starts = new ArrayList<>();
        String workingDirectory = System.getProperty("user.dir");
        if (workingDirectory != null) {
            starts.add(Path.of(workingDirectory));
        }
        CodeSource codeSource = FileSystemPrivateDocumentStorage.class
                .getProtectionDomain()
                .getCodeSource();
        if (codeSource != null) {
            try {
                starts.add(Path.of(codeSource.getLocation().toURI()));
            } catch (URISyntaxException | IllegalArgumentException ex) {
                throw new IllegalStateException(
                        "Could not determine the application location for storage validation.", ex);
            }
        }

        for (Path start : starts) {
            Path current = start.toAbsolutePath().normalize();
            if (!Files.isDirectory(current)) {
                current = current.getParent();
            }
            while (current != null) {
                if (Files.exists(current.resolve(".git"))) {
                    try {
                        return Optional.of(current.toRealPath());
                    } catch (IOException ex) {
                        throw new IllegalStateException(
                                "Could not verify the Git repository root for storage validation.", ex);
                    }
                }
                current = current.getParent();
            }
        }
        return Optional.empty();
    }

    @Override
    public String store(byte[] content, String extension) throws IOException {
        createPrivateRoot();
        String key = UUID.randomUUID() + extension;
        Path destination = resolve(key);
        createPrivateFile(destination);
        try {
            Files.write(destination, content, StandardOpenOption.WRITE);
        } catch (IOException | RuntimeException ex) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException cleanupFailure) {
                ex.addSuppressed(cleanupFailure);
            }
            throw ex;
        }
        return key;
    }

    private void createPrivateRoot() throws IOException {
        Files.createDirectories(root);
        setOwnerOnlyPermissions(root, Set.of(PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE));
    }

    private void createPrivateFile(Path destination) throws IOException {
        try {
            Files.createFile(destination, PosixFilePermissions.asFileAttribute(Set.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)));
        } catch (UnsupportedOperationException ex) {
            Files.createFile(destination);
        }
    }

    private void setOwnerOnlyPermissions(Path path, Set<PosixFilePermission> permissions) throws IOException {
        try {
            Files.setPosixFilePermissions(path, permissions);
        } catch (UnsupportedOperationException ignored) {
            // Windows ACLs inherit from the private storage directory.
        }
    }

    @Override
    public Path resolve(String storageKey) {
        if (storageKey == null || !storageKey.matches("^[0-9a-fA-F-]{36}\\.(pdf|jpg|jpeg|png)$")) {
            throw new IllegalArgumentException("Invalid private document key");
        }
        Path resolved = root.resolve(storageKey).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Invalid private document path");
        }
        return resolved;
    }

    @Override
    public void delete(String storageKey) throws IOException {
        Files.deleteIfExists(resolve(storageKey));
    }
}
