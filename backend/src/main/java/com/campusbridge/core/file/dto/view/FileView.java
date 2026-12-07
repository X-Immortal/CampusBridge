package com.campusbridge.core.file.dto.view;

import com.campusbridge.core.file.entity.StoredFile;

public record FileView(Long id, String fileName, String fileUrl, String contentType, Long size) {
    public static FileView from(StoredFile file, String url) {
        return new FileView(file.getId(), file.getFileName(), url, file.getContentType(), file.getSize());
    }
}
