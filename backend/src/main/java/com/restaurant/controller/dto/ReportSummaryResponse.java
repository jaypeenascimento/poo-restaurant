package com.restaurant.controller.dto;

import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderType;

import java.util.Map;

public record ReportSummaryResponse(
        double totalRevenue,
        long totalOrders,
        Map<OrderChannel, Double> revenueByChannel,
        Map<OrderType, Double> revenueByOrderType,
        long completedDeliveries,
        long failedDeliveries
) {
}
