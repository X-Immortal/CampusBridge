package com.campusbridge.task;

import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.entity.StoredFile;
import com.campusbridge.file.service.FileService;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.dto.view.CompletionSubmissionView;
import com.campusbridge.task.entity.CompletionProof;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.mapper.CompletionProofFileMapper;
import com.campusbridge.task.mapper.CompletionProofFileMapper.ProofFile;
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

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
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
        task.setId(uid(10));
        task.setRequesterId(uid(1));
        var first = new CompletionProof();
        first.setId(uid(21));
        var second = new CompletionProof();
        second.setId(uid(20));
        var shared = new StoredFile();
        shared.setId(uid(30));
        var other = new StoredFile();
        other.setId(uid(31));
        when(tasks.selectById(uid(10))).thenReturn(task);
        when(proofs.selectForTask(uid(10))).thenReturn(List.of(first, second));
        var proofIds = List.of(uid(21), uid(20));
        var fileIds = List.of(uid(31), uid(30));
        when(proofFiles.selectForProofs(proofIds))
                .thenReturn(List.of(new ProofFile(uid(21), uid(31)), new ProofFile(uid(21), uid(30)),
                        new ProofFile(uid(20), uid(30))));
        when(files.metadataByIds(fileIds)).thenReturn(Map.of(uid(30), shared, uid(31), other));

        var record = service.readRecord(uid(10), uid(1));

        assertThat(record.submissions()).extracting(CompletionSubmissionView::proof)
                .extracting(proof -> proof.id()).containsExactly(uid(21), uid(20));
        assertThat(record.submissions().get(0).attachments()).extracting(attachment -> attachment.fileUrl())
                .containsExactly("/custom/api/tasks/" + uid(10) + "/completion/" + uid(21) + "/images/" + uid(31),
                        "/custom/api/tasks/" + uid(10) + "/completion/" + uid(21) + "/images/" + uid(30));
        assertThat(record.submissions().get(1).attachments()).extracting(attachment -> attachment.fileUrl())
                .containsExactly("/custom/api/tasks/" + uid(10) + "/completion/" + uid(20) + "/images/" + uid(30));
        verify(proofFiles).selectForProofs(proofIds);
        verify(files).metadataByIds(fileIds);
        verifyNoMoreInteractions(proofFiles, files);
    }

    @Test
    void deniesMissingTaskBeforeLoadingProofData() {
        assertRejected(ErrorCode.TASK_NOT_FOUND, () -> service.readRecord(uid(8), uid(99)));
        verifyNoInteractions(disputes, proofs, proofFiles, histories, files);
    }
}
