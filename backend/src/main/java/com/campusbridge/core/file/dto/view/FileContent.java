package com.campusbridge.core.file.dto.view;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

public record FileContent(Resource resource, String contentType, long size) {
    public ResponseEntity<Resource> toResponse() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(contentType)).contentLength(size).body(resource);
    }
}
