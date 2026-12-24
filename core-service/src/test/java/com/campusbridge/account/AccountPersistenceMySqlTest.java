package com.campusbridge.account;

import com.campusbridge.account.dto.view.VerificationDetail;
import com.campusbridge.account.entity.CampusVerification;
import com.campusbridge.account.entity.UserProfile;
import com.campusbridge.account.enums.VerificationStatus;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.mapper.UserProfileMapper;
import com.campusbridge.account.security.IdentityCipher;
import com.campusbridge.account.service.impl.VerificationServiceImpl;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.service.FileService;
import com.campusbridge.support.ContentMySqlSupport;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_MYSQL_TEST_URL", matches = ".+")
@Sql(executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD, statements = {
    "DELETE FROM campus_verifications", "DELETE FROM user_profiles", "DELETE FROM files", "DELETE FROM users"
})
class AccountPersistenceMySqlTest extends ContentMySqlSupport {
    @Test
    void pendingVerificationUpdatesClearOptionalFieldsAndDeleteOnlyPendingRows() {
        verificationFile();
        jdbc.update("INSERT INTO campus_verifications(id,user_id,student_number_hash,evidence_file_id,real_name_cipher,"
                + "student_number_cipher,school,department,reject_reason,status) "
                + "VALUES(1,1,'123',99,'Name','12345678','Campus','Old department',"
                + "'Old reason','PENDING')");
        CampusVerificationMapper mapper = session.getMapper(CampusVerificationMapper.class);
        CampusVerification entity = mapper.selectById(1L);
        entity.setSchool("Updated campus");
        entity.setDepartment(null);
        entity.setRejectReason(null);
        assertThat(mapper.updatePending(entity)).isEqualTo(1);
        var updated = mapper.selectById(1L);
        assertThat(updated.getSchool()).isEqualTo("Updated campus");
        assertThat(updated.getDepartment()).isNull();
        assertThat(updated.getRejectReason()).isNull();
        assertThat(mapper.deletePending(1L, 1L)).isEqualTo(1);
        assertThat(mapper.selectById(1L)).isNull();
    }

    @Test
    void lateVerificationReviewCannotOverwriteFinalDecision() {
        verificationFile();
        jdbc.update("INSERT INTO campus_verifications(id,user_id,student_number_hash,evidence_file_id,real_name_cipher,"
                + "student_number_cipher,school,status) "
                + "VALUES(1,1,'123',99,'Name','12345678','Campus','PENDING')");
        CampusVerificationMapper mapper = session.getMapper(CampusVerificationMapper.class);
        CampusVerification earlier = mapper.selectById(1L);
        jdbc.update("UPDATE campus_verifications SET status='VERIFIED' WHERE id=1");
        earlier.setStatus(VerificationStatus.REJECTED);
        assertThat(mapper.updatePending(earlier)).isZero();
        assertThat(mapper.deletePending(1L, 1L)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT status FROM campus_verifications WHERE id=1", String.class))
                .isEqualTo("VERIFIED");
    }

    @Test
    void generatedProfileIdAndNullableFieldsRoundTripThroughBaseMapper() {
        UserProfileMapper profiles = session.getMapper(UserProfileMapper.class);
        UserProfile profile = new UserProfile();
        profile.setUserId(1L);
        profile.setNickname("Student");
        profile.setBio("Old bio");
        profile.setInterestTags(List.of("reading"));
        profile.setSkillTags(List.of("writing"));
        profile.setCreatedAt(LocalDateTime.now());
        profile.setUpdatedAt(LocalDateTime.now());
        assertThat(profiles.insert(profile)).isEqualTo(1);
        assertThat(profile.getId()).isPositive();

        UserProfile current = profiles.selectByUserId(1L);
        assertThat(current.getInterestTags()).containsExactly("reading");
        assertThat(current.getSkillTags()).containsExactly("writing");
        current.setBio(null);
        current.setInterestTags(null);
        assertThat(profiles.updateById(current)).isEqualTo(1);
        UserProfile updated = profiles.selectById(profile.getId());
        assertThat(updated.getNickname()).isEqualTo("Student");
        assertThat(updated.getBio()).isNull();
        assertThat(updated.getInterestTags()).isNull();
        assertThat(profiles.deleteById(profile.getId())).isEqualTo(1);
        assertThat(profiles.selectByUserId(1L)).isNull();
    }

    private void verificationFile() {
        jdbc.update("INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size)"
                + " VALUES(99,1,'VERIFICATION','fixture/card.png','card.png','image/png',1)");
    }

    @Test
    void verificationPaginationCountsOnlyPendingRowsAndKeepsEmptyPageTotal() {
        verificationFile();
        var cipher = new IdentityCipher("test-only");
        jdbc.update("INSERT INTO users(id,email,password_hash) VALUES (3,'c@example.test','unused')");
        for (int index = 1; index <= 3; index++) {
            String number = "12345" + index;
            jdbc.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                    + "student_number_hash,evidence_file_id,school,status,created_at) VALUES(?,?,?,?,99,'Campus',?,?)",
                    index, cipher.encrypt("row" + index), cipher.encrypt(number), cipher.index(number),
                    index == 3 ? "VERIFIED" : "PENDING", "2026-01-0" + index);
        }
        VerificationServiceImpl service = new VerificationServiceImpl(
                session.getMapper(CampusVerificationMapper.class), session.getMapper(UserMapper.class),
                mock(FileService.class), cipher, mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
        var page = service.listPending(2, 1);
        assertThat(page.total()).isEqualTo(2);
        assertThat(page.items()).extracting(VerificationDetail::realName).containsExactly("row1");
        var beyondEnd = service.listPending(3, 1);
        assertThat(beyondEnd.items()).isEmpty();
        assertThat(beyondEnd.total()).isEqualTo(2);
    }
}
