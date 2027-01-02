package com.campusbridge.file.dto.view;

import com.campusbridge.file.entity.StoredFile;
import java.util.UUID;

public record FileView(UUID id, String fileName, String fileUrl, String contentType, Long size) {
    public static FileView from(StoredFile file, String url) {
        return new FileView(file.getId(), file.getFileName(), url, file.getContentType(), file.getSize());
    }
}
