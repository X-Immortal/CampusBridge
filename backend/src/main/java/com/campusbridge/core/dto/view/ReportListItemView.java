package com.campusbridge.core.dto.view;

import com.campusbridge.core.entity.Report;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReportListItemView {
    private Report report;
    private String handlerName;
}
