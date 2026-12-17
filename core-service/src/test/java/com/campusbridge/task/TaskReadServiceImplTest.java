package com.campusbridge.task;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.entity.StoredFile;
import com.campusbridge.file.service.FileService;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.dto.view.CompletionSubmissionView;
import com.campusbridge.task.entity.CompletionProof;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.mapper.CompletionProofFileMapper.ProofFile;
import com.campusbridge.task.mapper.CompletionProofFileMapper;
import com.campusbridge.task.mapper.CompletionProofMapper;
import com.campusbridge.task.mapper.TaskDisputeMapper;
import com.campusbridge.task.mapper.TaskHistoryMapper;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.mapper.TaskNegotiationMapper;
import com.campusbridge.task.service.impl.TaskReadServiceImpl;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskReadServiceImplTest {
    @Mock private EscrowService escrow;
    @Mock private TaskMapper tasks;
    @Mock private TaskDisputeMapper disputes;
    @Mock private CompletionProofMapper proofs;
    @Mock private CompletionProofFileMapper proofFiles;
    @Mock private TaskHistoryMapper histories;
    @Mock private FileService files;
    @Mock private TaskNegotiationMapper negotiations;

    private TaskReadServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TaskReadServiceImpl(tasks, escrow, disputes, proofs, proofFiles,
                histories, negotiations, files, new ApiPaths(" /custom/api/ "));
    }

    @Test
    void batchesAttachmentLinksAndMetadataWhileKeepingEachProofsProtectedUrls() {
        var task = new Task();
        task.setId(10L);
        task.setRequesterId(1L);
        var first = new CompletionProof();
        first.setId(21L);
        var second = new CompletionProof();
        second.setId(20L);
        var shared = new StoredFile();
        shared.setId(30L);
        var other = new StoredFile();
        other.setId(31L);
        when(tasks.selectById(10L)).thenReturn(task);
        when(proofs.selectForTask(10L)).thenReturn(List.of(first, second));
        var proofIds = List.of(21L, 20L);
        var fileIds = List.of(31L, 30L);
        when(proofFiles.selectForProofs(proofIds))
                .thenReturn(List.of(new ProofFile(21L, 31L), new ProofFile(21L, 30L), new ProofFile(20L, 30L)));
        when(files.metadataByIds(fileIds)).thenReturn(Map.of(30L, shared, 31L, other));

        var record = service.readRecord(10, 1);

        assertThat(record.submissions()).extracting(CompletionSubmissionView::proof)
                .extracting(proof -> proof.id()).containsExactly(21L, 20L);
        assertThat(record.submissions().get(0).attachments()).extracting(attachment -> attachment.fileUrl())
                .containsExactly("/custom/api/tasks/10/completion/21/images/31",
                        "/custom/api/tasks/10/completion/21/images/30");
        assertThat(record.submissions().get(1).attachments()).extracting(attachment -> attachment.fileUrl())
                .containsExactly("/custom/api/tasks/10/completion/20/images/30");
        verify(proofFiles).selectForProofs(proofIds);
        verify(files).metadataByIds(fileIds);
        verifyNoMoreInteractions(proofFiles, files);
    }

    @Test
    void deniesMissingTaskBeforeLoadingProofData() {
        assertThatThrownBy(() -> service.readRecord(8, 99)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(disputes, proofs, proofFiles, histories, files);
    }
}
