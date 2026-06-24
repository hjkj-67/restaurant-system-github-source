package com.example.demo.restaurant.model;

import java.math.BigDecimal;
import java.util.List;

public record MemberLibrary(
        int memberCount,
        BigDecimal totalRechargeAmount,
        BigDecimal totalBalance,
        int totalPoints,
        List<MemberLibraryItem> members
) {
}
