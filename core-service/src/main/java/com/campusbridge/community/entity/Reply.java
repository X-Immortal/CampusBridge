package com.campusbridge.community.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.campusbridge.community.enums.ReplyStatus;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("replies")
public class Reply {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID postId;
    private UUID authorId;
    private UUID rootReplyId;
    private UUID parentReplyId;
    private String content;
    private ReplyStatus status;
    private Integer likeCount;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
