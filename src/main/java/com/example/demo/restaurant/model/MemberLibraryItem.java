package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record MemberLibraryItem(
        long id,
        String name,
        String phone,
        String level,
        BigDecimal balance,
        int points,
        LocalDateTime createdAt,
        BigDecimal totalRechargeAmount,
        BigDecimal totalBalanceConsumed,
        int totalPointsEarned,
        int totalPointsConsumed,
        List<MemberRechargeRecord> rechargeRecords,
        List<MemberBalanceLog> balanceLogs,
        List<MemberPointsLog> pointsLogs
) {
}
