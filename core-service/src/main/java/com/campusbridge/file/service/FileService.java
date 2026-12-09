package com.campusbridge.file.service;

import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.entity.StoredFile;
import com.campusbridge.file.enums.FilePurpose;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {
    StoredFile save(Long uploaderId, FilePurpose purpose, MultipartFile upload);
    void lockEvidenceFiles(List<Long> fileIds);
    Map<Long, StoredFile> metadataByIds(Collection<Long> ids);
    FileContent read(Long fileId);
}
