package com.campusbridge.task.dto.view;

import com.campusbridge.file.dto.view.FileView;
import java.util.List;

public record CompletionSubmissionView(CompletionProofView proof, List<FileView> attachments) {
}
