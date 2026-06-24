package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.util.List;

public record BusinessOverview(
        String startAt,
        String endAt,
        BigDecimal revenue,
        BigDecimal orderAmount,
        BigDecimal paidAmount,
        BigDecimal unpaidAmount,
        int orderCount,
        int openOrderCount,
        int tableCount,
        int busyTableCount,
        int dishCount,
        int memberCount,
        List<PaymentRecord> paymentDetails,
        List<RevenuePoint> revenueTrend,
        List<DishSalesItem> dishSales
) {
}
