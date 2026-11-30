package com.restaurant.controller;

import com.restaurant.config.RequireRoles;
import com.restaurant.controller.dto.ReportSummaryResponse;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/summary")
    @RequireRoles({UserRole.MANAGER})
    public ReportSummaryResponse getSummary() {
        return reportService.getSummary();
    }
}
