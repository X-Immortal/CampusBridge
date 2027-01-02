package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.task.dto.view.DisputeView;
import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.DisputeStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface DisputeService {
    TaskDispute open(UUID user, UUID taskId, String reason, List<MultipartFile> images);

    void supplement(UUID user, UUID id, String note, List<MultipartFile> images);

    TaskDispute claim(UUID admin, UUID id);

    DisputeView read(UUID user, UUID id);

    FileContent image(UUID user, UUID id, UUID fileId);

    TaskDispute resolve(UUID admin, UUID id, DisputeRuling ruling, String note, long evidenceVersion);

    PagedResult<TaskDispute> list(DisputeStatus status, int page, int size);
}
