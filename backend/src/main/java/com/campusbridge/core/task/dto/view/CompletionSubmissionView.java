package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.file.dto.FileView;
import com.campusbridge.core.task.entity.CompletionProof;
import java.util.List;

public record CompletionSubmissionView(CompletionProof proof, List<FileView> attachments) {
}
