package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.task.dto.view.DisputeView;
import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.DisputeStatus;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface DisputeService {
    TaskDispute open(long user, long taskId, String reason, List<MultipartFile> images);

    void supplement(long user, long id, String note, List<MultipartFile> images);

    TaskDispute claim(long admin, long id);

    DisputeView read(long user, long id);

    FileContent image(long user, long id, long fileId);

    TaskDispute resolve(long admin, long id, DisputeRuling ruling, String note, long latestEvidenceId);

    PagedResult<TaskDispute> list(DisputeStatus status, int page, int size);
}
