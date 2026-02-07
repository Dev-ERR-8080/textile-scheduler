package org.example.textilescheduler.services;

import org.example.textilescheduler.model.Order;

import java.util.List;

public class Scoring {
    public double calculateScore(List<Order> schedule, int totalCleaningTime) {
        // Score = 40% x (1-cleaning_time/max) + 30% x (slack) + 20% (profit) + 10% (rush) [cite: 55, 56, 57]
        double cleaningScore = 0.4 * (1 - (totalCleaningTime / 348.0)); // 5.8 hrs = 348 mins max [cite: 58]
        // ... add other weighted components
        return cleaningScore * 100;
    }
}
