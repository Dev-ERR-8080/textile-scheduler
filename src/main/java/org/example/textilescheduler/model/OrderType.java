package org.example.textilescheduler.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


public enum OrderType {
    RUSH(1.30, 8, 12),      // 30% premium, 8-12h deadline
    STANDARD(1.00, 24, 48), // Normal pricing, 24-48h deadline
    BULK(0.95, 48, 72);     // 5% discount, 48h+ deadline

    private final double priceMultiplier;
    private final int minDeadlineHours;
    private final int maxDeadlineHours;

    OrderType(double priceMultiplier, int min, int max) {
        this.priceMultiplier = priceMultiplier;
        this.minDeadlineHours = min;
        this.maxDeadlineHours = max;
    }

    public double getPriceMultiplier() { return priceMultiplier; }
}
