package com.campusbridge.discovery;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.TestIds.newId;
import static com.campusbridge.support.TestImages.png;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskVisibilityMySqlTest extends TaskBrowseMySqlSupport {
    @Autowired private FileService files;

    @Test
    void reviewsDistinguishMissingResourcesFromForbiddenFulfillments() throws Exception {
        UUID taskId = task("active", "IN_PROGRESS", 24);
        mvc.perform(get("/tasks/{id}/reviews", taskId).header("Authorization", bearer(provider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get("/tasks/{id}/reviews", taskId).header("Authorization", bearer(insertUser())))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(get("/tasks/{id}/reviews", UUID.randomUUID()).header("Authorization", bearer(owner)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("TASK_NOT_FOUND"));
        mvc.perform(get("/users/{id}/reviews", UUID.randomUUID()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(get("/users/{id}/review-summary", UUID.randomUUID()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(get("/users/{id}/reviews", owner).param("page", "0"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("page"));
    }

    @Test
    void onlyParticipantsAndTheHandlingAdminCanReadDisputedProofFilesAndReviews() throws Exception {
        UUID handler = insertUser(UserRole.ADMIN);
        UUID otherAdmin = insertUser(UserRole.ADMIN);
        UUID taskId = task("disputed", "COMPLETED", 24);
        jdbc.update("""
                INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status,ruling,
                        ruling_note,handler_id,handled_at)
                VALUES(?,?,?,'PROVIDER','delivery','RESOLVED','FAVOR_PROVIDER','accepted',?,NOW())
                """, newId(), taskId, provider, handler);
        jdbc.update("""
                INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating)
                VALUES(?,?,?,?,'PROVIDER',5)
                """, newId(), taskId, owner, provider);
        jdbc.update("""
                INSERT INTO completion_proofs(id,task_id,submitter_id,description,delivery_deadline)
                VALUES(?,?,?,'sent',NOW())
                """, newId(), taskId, provider);
        UUID proof = jdbc.queryForObject("SELECT id FROM completion_proofs WHERE task_id=?",
                UUID.class, taskId);
        UUID file = files.save(provider, FilePurpose.COMPLETION_PROOF,
                png("files", "proof.png")).getId();
        UUID secondFile = files.save(provider, FilePurpose.COMPLETION_PROOF,
                png("files", "second.png")).getId();
        jdbc.update("INSERT INTO completion_proof_files(proof_id,file_id,sort_order) VALUES(?,?,0),(?,?,1)",
                proof, file, proof, secondFile);
        String path = "/tasks/" + taskId;
        String image = "/completion/" + proof + "/images/" + file;
        UUID dispute = jdbc.queryForObject("SELECT id FROM task_disputes WHERE task_id=?", UUID.class, taskId);
        UUID evidence = files.save(provider, FilePurpose.DISPUTE_EVIDENCE,
                png("files", "evidence.png")).getId();
        UUID secondEvidence = files.save(owner, FilePurpose.DISPUTE_EVIDENCE,
                png("files", "second-evidence.png")).getId();
        jdbc.update("INSERT INTO task_dispute_files(dispute_id,uploader_id,file_id,note) "
                + "VALUES(?,?,?,'response'),(?,?,?,'delivery')",
                dispute, owner, secondEvidence, dispute, provider, evidence);
        String disputePath = "/disputes/" + dispute;
        String disputeImage = disputePath + "/images/" + evidence;
        String publicPrefix = "/api/v1";
        byte[] expected = png("files", "proof.png").getBytes();
        for (UUID reader : new UUID[]{owner, provider, handler}) {
            mvc.perform(get(disputeImage).header("Authorization", bearer(reader)))
                    .andExpect(status().isOk()).andExpect(content().bytes(expected));
            mvc.perform(get(path + image).header("Authorization", bearer(reader)))
                    .andExpect(status().isOk()).andExpect(content().bytes(expected));
            mvc.perform(get(path + "/reviews").header("Authorization", bearer(reader)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].rating").value(5));
        }
        mvc.perform(get(path).header("Authorization", bearer(handler)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.dispute.id").value(dispute.toString()))
                .andExpect(jsonPath("$.data.routeHint").value("private"))
                .andExpect(jsonPath("$.data.submissions[0].attachments[0].fileUrl").value(publicPrefix + path + image))
                .andExpect(jsonPath("$.data.submissions[0].attachments[1].fileUrl")
                        .value(publicPrefix + path + "/completion/" + proof + "/images/" + secondFile));
        mvc.perform(get(disputePath).header("Authorization", bearer(handler)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.images.length()").value(2))
                .andExpect(jsonPath("$.data.images[0].file.fileUrl").value(publicPrefix + disputeImage))
                .andExpect(jsonPath("$.data.images[1].file.fileUrl")
                        .value(publicPrefix + disputePath + "/images/" + secondEvidence))
                .andExpect(jsonPath("$.data.submissions[0].attachments.length()").value(2));
        mvc.perform(get(path).header("Authorization", bearer(otherAdmin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.dispute").doesNotExist())
                .andExpect(jsonPath("$.data.submissions").doesNotExist());
        mvc.perform(get(disputeImage).header("Authorization", bearer(otherAdmin))).andExpect(status().isNotFound());
        mvc.perform(get(path + image).header("Authorization", bearer(otherAdmin))).andExpect(status().isNotFound());
        mvc.perform(get(path + "/reviews").header("Authorization", bearer(otherAdmin)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(get("/tasks/" + task("other-task", "OPEN", 24) + image)
                .header("Authorization", bearer(owner))).andExpect(status().isNotFound());
    }

    @Test
    void taskDetailSharesProviderIdentityButRestrictsPrivateInstructionsToParticipants() throws Exception {
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES(?,?,'已选帮助者')", newId(), provider);
        UUID id = task("active", "IN_PROGRESS", 24);
        String path = "/tasks/" + id;
        mvc.perform(get(path))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.title").value(prefix + "active"))
                .andExpect(jsonPath("$.data.providerId").value(provider.toString()))
                .andExpect(jsonPath("$.data.providerName").value("已选帮助者"))
                .andExpect(jsonPath("$.data.sensitiveReason").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.routeHint").doesNotExist());
        mvc.perform(get(path).header("Authorization", bearer(insertUser())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.providerName").value("已选帮助者"))
                .andExpect(jsonPath("$.data.routeHint").doesNotExist());
        for (UUID participant : new UUID[]{owner, provider}) {
            mvc.perform(get(path).header("Authorization", bearer(participant)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").value("private"));
        }
    }

    @Test
    void cancelledTaskHidesPrivateInstructionsFromFormerParticipantsAndAdmins() throws Exception {
        UUID applicant = insertUser();
        UUID admin = insertUser(UserRole.ADMIN);
        UUID id = task("cancelled", "CANCELLED", 24);
        jdbc.update("""
                INSERT INTO task_applications(id,task_id,applicant_id,message,status,handled_at)
                VALUES(?,?,?,'fixture','WITHDRAWN',NOW())
                """, newId(), id, applicant);
        String path = "/tasks/" + id;
        mvc.perform(get(path).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").value("private"));
        mvc.perform(get(path).header("Authorization", bearer(applicant)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").doesNotExist())
                .andExpect(jsonPath("$.data.cancellationReason").doesNotExist());
        for (UUID reader : new UUID[]{provider, admin}) {
            mvc.perform(get(path).header("Authorization", bearer(reader)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.routeHint").doesNotExist());
        }
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization", bearer(insertUser()))).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_REVIEW", "REJECTED"})
    void unpublishedTaskOnlyVisibleToOwnerAndAdmin(String state) throws Exception {
        String path = "/tasks/" + task(state, state, 24);
        mvc.perform(get(path).header("Authorization", bearer(owner))).andExpect(status().isOk());
        mvc.perform(get(path).header("Authorization", bearer(insertUser(UserRole.ADMIN)))).andExpect(status().isOk());
        mvc.perform(get(path).header("Authorization", bearer(insertUser()))).andExpect(status().isNotFound());
    }
}
