package com.campusbridge.community;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.community.service.PostService;
import com.campusbridge.support.MySqlTestSupport;
import com.campusbridge.support.TestCaller;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestImages.png;

@AutoConfigureMockMvc
@RecordApplicationEvents
@Transactional
abstract class CommunityMySqlSupport extends MySqlTestSupport implements TestCaller {
    @Autowired PostService posts;
    @Autowired MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    UUID owner;
    UUID peer;
    UUID admin;

    @BeforeEach
    void seed() {
        owner = insertUser();
        peer = insertUser();
        admin = insertUser(UserRole.ADMIN);
    }

    MockMultipartFile postImage() {
        return png("files", "post.png");
    }

    String bearer(UUID userId, UserRole role) {
        return "Bearer " + tokens.issueAccessToken(userId, role, false, SESSION);
    }

    UUID pendingTicket(UUID postId) {
        return jdbc.queryForObject("""
                SELECT id FROM content_review_tickets
                 WHERE target_type='POST' AND target_id=? AND status='PENDING'
                """, UUID.class, postId);
    }
}
