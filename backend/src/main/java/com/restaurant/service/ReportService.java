package com.restaurant.service;

import com.restaurant.controller.dto.ReportSummaryResponse;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentStatus;
import com.restaurant.domain.model.DeliveryOrder;
import com.restaurant.domain.model.Money;
import com.restaurant.domain.model.Order;
import com.restaurant.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {

    private final OrderRepository orderRepository;

    public ReportService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public ReportSummaryResponse getSummary() {
        List<Order> allOrders = orderRepository.findAll();

        Map<OrderChannel, Double> revenueByChannel = new EnumMap<>(OrderChannel.class);
        for (OrderChannel channel : OrderChannel.values()) {
            revenueByChannel.put(channel, 0.0);
        }

        Map<OrderType, Double> revenueByOrderType = new EnumMap<>(OrderType.class);
        for (OrderType orderType : OrderType.values()) {
            revenueByOrderType.put(orderType, 0.0);
        }

        double totalRevenue = 0.0;
        long totalOrders = 0;
        long completedDeliveries = 0;
        long failedDeliveries = 0;

        for (Order order : allOrders) {
            if (order.getPayment() != null && order.getPayment().getStatus() == PaymentStatus.CONFIRMED) {
                double orderTotal = order.getFinalTotal();
                totalRevenue = Money.round(totalRevenue + orderTotal);
                totalOrders++;

                revenueByChannel.compute(order.getChannel(), (k, v) -> Money.round((v == null ? 0.0 : v) + orderTotal));
                revenueByOrderType.compute(order.getOrderType(), (k, v) -> Money.round((v == null ? 0.0 : v) + orderTotal));
            }

            if (order instanceof DeliveryOrder delivery) {
                if (delivery.getStatus() == OrderStatus.COMPLETED) {
                    completedDeliveries++;
                } else if (delivery.getStatus() == OrderStatus.DELIVERY_FAILED) {
                    failedDeliveries++;
                }
            }
        }

        return new ReportSummaryResponse(
                totalRevenue,
                totalOrders,
                revenueByChannel,
                revenueByOrderType,
                completedDeliveries,
                failedDeliveries
        );
    }
}
