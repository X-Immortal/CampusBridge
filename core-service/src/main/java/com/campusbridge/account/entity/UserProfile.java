package com.campusbridge.account.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.campusbridge.common.enums.Campus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName(value = "user_profiles", autoResultMap = true)
public class UserProfile {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID userId;
    private String nickname;
    private String bio;
    private Campus campus;
    private String college;
    @JsonIgnore
    private UUID avatarFileId;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> interestTags;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> skillTags;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
