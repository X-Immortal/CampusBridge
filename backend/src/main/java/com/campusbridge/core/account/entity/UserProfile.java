package com.campusbridge.core.account.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_profiles")
public class UserProfile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String nickname;
    private String bio;
    private String campus;
    private String college;
    private String contactInfo;
    @JsonIgnore
    private Long avatarFileId;
    private String interestTags;
    private String skillTags;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    public String getAvatarUrl() {
        return avatarFileId == null ? null : "/api/v1/users/" + userId + "/avatar";
    }
}
