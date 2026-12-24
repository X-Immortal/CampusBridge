package com.campusbridge.account;

import com.campusbridge.account.service.UserFollowService;
import com.campusbridge.account.service.UserProfileService;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.ConcurrentActions.runTogether;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class UserRelationsIntegrationTest extends AccountIntegrationSupport {
    @Autowired private UserFollowService follows;
    @Autowired private UserProfileService profiles;

    @Test
    void concurrentFollowNotifiesOnceAndMutualFollowDisappearsWhenEitherSideBlocks() throws Exception {
        String firstEmail = UUID.randomUUID() + "@example.test";
        long first = register(firstEmail);
        long second = register(UUID.randomUUID() + "@example.test");
        String firstSession = authorization(firstEmail);
        String route = "/users/" + second;
        String avatar = profiles.updateAvatar(second, png("file", "avatar.png"));
        mvc.perform(post("/users/" + first + "/follow").header("Authorization", firstSession))
                .andExpect(status().isBadRequest());

        runTogether(() -> follows.follow(first, second), () -> follows.follow(first, second));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM notifications WHERE receiver_id = ? AND type = 'USER_FOLLOWED'
                    AND related_type = 'USER' AND related_id = ?
                """, Integer.class, second, first)).isOne());
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM user_follows WHERE follower_id = ? AND followee_id = ?
                """, Integer.class, first, second)).isOne();
        mvc.perform(get(route + "/followers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userId").value(first))
                .andExpect(jsonPath("$.data.items[0].mutualFollow").value(false));
        mvc.perform(get(route + "/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followerCount").value(1))
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(false));

        follows.follow(second, first);
        mvc.perform(get(route + "/following"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].nickname").value("测试同学"))
                .andExpect(jsonPath("$.data.items[0].mutualFollow").value(true))
                .andExpect(jsonPath("$.data.items[0].followedAt").exists());
        mvc.perform(get(route + "/profile").header("Authorization", firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followingCount").value(1))
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(true))
                .andExpect(jsonPath("$.data.mutualFollow").value(true));
        mvc.perform(get("/users/" + first + "/profile").header("Authorization", firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(false))
                .andExpect(jsonPath("$.data.mutualFollow").value(false));

        mvc.perform(post("/blocks/" + second).header("Authorization", firstSession)).andExpect(status().isOk());
        assertThat(follows.following(first, 1, 20).items()).isEmpty();
        assertThat(follows.followers(first, 1, 20).items()).isEmpty();
        mvc.perform(get("/blocks").header("Authorization", firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].blockedNickname").value("测试同学"))
                .andExpect(jsonPath("$.data[0].blockedAvatarUrl").value(avatar));
        mvc.perform(delete(route + "/follow").header("Authorization", firstSession)).andExpect(status().isNoContent());
        mvc.perform(get("/users/9223372036854775807/followers")).andExpect(status().isNotFound());
    }

    @Test
    void nicknameSearchRanksExactMatchesBeforePaginating() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long partial = register(email);
        long exact = register(UUID.randomUUID() + "@example.test");
        jdbc.update("UPDATE user_profiles SET nickname = 'A校园书友' WHERE user_id = ?", partial);
        jdbc.update("UPDATE user_profiles SET nickname = '校园书友', college = '文学院', bio = '一起读小说' "
                + "WHERE user_id = ?", exact);
        String token = authorization(email);

        mvc.perform(post("/users/" + exact + "/follow").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/users/search").param("keyword", " 校园书友 ").param("size", "1")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].userId").value(exact))
                .andExpect(jsonPath("$.data.items[0].college").value("文学院"))
                .andExpect(jsonPath("$.data.items[0].bio").value("一起读小说"))
                .andExpect(jsonPath("$.data.items[0].followedByCurrentUser").value(true));
        mvc.perform(get("/users/search").param("keyword", "一起读小说").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(delete("/users/" + exact + "/follow").header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/users/search").param("keyword", "校园书友").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].followedByCurrentUser").value(false));
        mvc.perform(get("/users/search").param("keyword", "校园书友").param("size", "1").param("page", "2")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userId").value(partial));
    }
}
