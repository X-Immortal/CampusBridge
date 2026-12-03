package com.campusbridge.core.report.dto.view;

import com.campusbridge.core.report.entity.Report;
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
