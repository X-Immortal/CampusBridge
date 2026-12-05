package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.file.dto.FileView;
import java.util.List;

public record CompletionSubmissionView(CompletionProofView proof, List<FileView> attachments) {
}
