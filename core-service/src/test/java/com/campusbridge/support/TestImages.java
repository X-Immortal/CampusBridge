package com.campusbridge.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;

public final class TestImages {
    private TestImages() {
    }

    public static MockMultipartFile png(String part, String name) {
        try {
            var resource = new ClassPathResource("files/pixel.png");
            return new MockMultipartFile(part, name, "image/png", resource.getContentAsByteArray());
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
