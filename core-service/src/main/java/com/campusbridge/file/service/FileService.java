package com.campusbridge.file.service;

import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.entity.StoredFile;
import com.campusbridge.file.enums.FilePurpose;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {
    StoredFile save(UUID uploaderId, FilePurpose purpose, MultipartFile upload);
    void lockEvidenceFiles(List<UUID> fileIds);
    Map<UUID, StoredFile> metadataByIds(Collection<UUID> ids);
    FileContent read(UUID fileId);
}
