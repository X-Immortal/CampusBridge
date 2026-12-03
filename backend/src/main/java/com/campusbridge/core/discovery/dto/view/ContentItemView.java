package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.task.enums.RewardType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContentItemView {
    private ContentItemType itemType;
    private Long sourceId;
    private String title;
    private String summary;
    private Long authorId;
    private String authorName;
    private String category;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime sortTime;
    private RewardType rewardType;
    private Integer rewardAmount;
    private String rewardDescription;
}
