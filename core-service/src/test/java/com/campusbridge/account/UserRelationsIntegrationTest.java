package com.campusbridge.account;

import com.campusbridge.account.service.UserFollowService;
import com.campusbridge.account.service.UserProfileService;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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

class UserRelationsIntegrationTest extends AccountIntegrationSupport {
    @Autowired private UserFollowService follows;
    @Autowired private UserProfileService profiles;

    @Test
    void concurrentFollowNotifiesOnceAndMutualFollowDisappearsWhenEitherSideBlocks() throws Exception {
        String firstEmail = newEmail();
        UUID first = register(firstEmail);
        UUID second = register(newEmail());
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
                .andExpect(jsonPath("$.data.items[0].userId").value(first.toString()))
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
        mvc.perform(get("/users/{id}/followers", UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void nicknameSearchRanksExactMatchesBeforePaginating() throws Exception {
        String email = newEmail();
        UUID partial = register(email);
        UUID exact = register(newEmail());
        String keyword = "校园书友" + exact.toString().substring(24);
        jdbc.update("UPDATE user_profiles SET nickname=? WHERE user_id=?", "A" + keyword, partial);
        jdbc.update("UPDATE user_profiles SET nickname=?, college='文学院', bio='一起读小说' WHERE user_id=?",
                keyword, exact);
        String token = authorization(email);

        mvc.perform(post("/users/" + exact + "/follow").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/users/search").param("keyword", " " + keyword + " ").param("size", "1")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].userId").value(exact.toString()))
                .andExpect(jsonPath("$.data.items[0].college").value("文学院"))
                .andExpect(jsonPath("$.data.items[0].bio").value("一起读小说"))
                .andExpect(jsonPath("$.data.items[0].followedByCurrentUser").value(true));
        mvc.perform(get("/users/search").param("keyword", "一起读小说").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(delete("/users/" + exact + "/follow").header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/users/search").param("keyword", keyword).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].followedByCurrentUser").value(false));
        mvc.perform(get("/users/search").param("keyword", keyword).param("size", "1").param("page", "2")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userId").value(partial.toString()));
    }
}
