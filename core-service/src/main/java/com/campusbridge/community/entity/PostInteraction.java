package com.campusbridge.community.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.campusbridge.community.enums.InteractionTargetType;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.community.enums.PostInteractionType;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("post_interactions")
public class PostInteraction {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID userId;
    private InteractionTargetType targetType;
    private UUID targetId;
    private PostInteractionType type;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
