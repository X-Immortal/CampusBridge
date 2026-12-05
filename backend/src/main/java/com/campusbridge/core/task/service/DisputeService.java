package com.campusbridge.core.task.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.file.dto.view.FileContent;
import com.campusbridge.core.task.dto.view.DisputeView;
import com.campusbridge.core.task.entity.TaskDispute;
import com.campusbridge.core.task.enums.DisputeRuling;
import com.campusbridge.core.task.enums.DisputeStatus;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface DisputeService {
    TaskDispute open(long user, long taskId, String reason, List<MultipartFile> images);

    void supplement(long user, long id, String note, List<MultipartFile> images);

    TaskDispute claim(long admin, long id);

    DisputeView read(long user, long id);

    FileContent image(long user, long id, long fileId);

    TaskDispute resolve(long admin, long id, DisputeRuling ruling, String note);

    PagedResult<TaskDispute> list(DisputeStatus status, int page, int size);
}
