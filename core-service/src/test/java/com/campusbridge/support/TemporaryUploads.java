package com.campusbridge.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.util.FileSystemUtils;

/** The upload directory lives as long as the cached Spring context that uses it. */
final class TemporaryUploads implements DynamicPropertyRegistrar, AutoCloseable {
    private final Path root;

    TemporaryUploads() throws IOException {
        root = Files.createTempDirectory("campusbridge-test-uploads-");
    }

    @Override
    public void accept(DynamicPropertyRegistry properties) {
        properties.add("campusbridge.files.root", root::toString);
    }

    @Override
    public void close() throws IOException {
        FileSystemUtils.deleteRecursively(root);
    }
}
