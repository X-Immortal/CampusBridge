package com.campusbridge.core.dashboard.dto.view;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardDistributionItem {
    private String code;
    private Long count;
}
