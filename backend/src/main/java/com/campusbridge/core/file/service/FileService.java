package com.campusbridge.core.file.service;

import com.campusbridge.core.file.dto.view.FileContent;
import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.file.entity.StoredFile;
import com.campusbridge.core.file.enums.FilePurpose;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {
    StoredFile save(Long uploaderId, FilePurpose purpose, MultipartFile upload);
    void lockEvidenceFiles(List<Long> fileIds);
    FileView view(Long fileId, String businessUrl);
    Map<Long, StoredFile> metadataByIds(Collection<Long> ids);
    FileContent read(Long fileId);
}
