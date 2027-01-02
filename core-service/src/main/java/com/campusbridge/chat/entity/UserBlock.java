package com.campusbridge.chat.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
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
@TableName("user_blocks")
public class UserBlock {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID blockerId;
    private UUID blockedId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
