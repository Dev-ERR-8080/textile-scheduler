//package org.example.textilescheduler.services;
//
//import org.example.textilescheduler.DTO.DaySimulationResultDto;
//import org.example.textilescheduler.DTO.OverallSimulationStatsDto;
//import org.example.textilescheduler.DTO.SimulationDayStats;
//import org.example.textilescheduler.DTO.SimulationReportDto;
//import org.example.textilescheduler.engine.ScheduleEngine;
//import org.example.textilescheduler.exception.BusinessException;
//import org.example.textilescheduler.model.Order;
//import org.springframework.stereotype.Service;
//
//import java.util.ArrayList;
//import java.util.List;
//import java.util.Random;
//
//@Service
//public class SimulationService {
//
//    private final ScheduleEngine scheduleEngine;
//
//    public SimulationService(ScheduleEngine scheduleEngine) {
//        this.scheduleEngine = scheduleEngine;
//    }
//
//    public SimulationReportDto runAutoSimulation(int days) {
//
//        List<DaySimulationResultDto> dailyResults = new ArrayList<>();
//        Random random = new Random(42); // reproducible
//
//        double totalCleaning = 0;
//        double totalScore = 0;
//        double totalCompliance = 0;
//        int totalRushMet = 0;
//
//        double bestScore = Double.MIN_VALUE;
//        double worstScore = Double.MAX_VALUE;
//
//        for (int day = 1; day <= days; day++) {
//            try {
//                int ordersPerDay = random.nextInt(101); // 0–100
//
//                OrderGenerator generator = new OrderGenerator(day * 999L);
//                List<Order> orders = new ArrayList<>();
//
//                for (int i = 0; i < ordersPerDay; i++) {
//                    Order order = generator.generateFeasibleOrder(i);
//                    if (order != null) {
//                        orders.add(order);
//                    }
//                }
//
//                // Edge case: no orders today
//                if (orders.isEmpty()) {
//                    dailyResults.add(new DaySimulationResultDto(day, 0, 0, 0, 0, 0, 100, 0));
//                    continue;
//                }
//
//                List<Order> optimized = scheduleEngine.generateOptimizedSchedule(orders);
//                SimulationDayStats stats = scheduleEngine.evaluateSchedule(optimized);
//
//                dailyResults.add(
//                        new DaySimulationResultDto(
//                                day,
//                                orders.size(),
//                                stats.getProductionHours(),
//                                stats.getCleaningHours(),
//                                stats.getAvgSlackHours(),
//                                stats.getRushOrdersMet(),
//                                stats.getCompliancePercent(),
//                                stats.getScore()
//                        )
//                );
//
//                totalCleaning += stats.getCleaningHours();
//                totalScore += stats.getScore();
//                totalCompliance += stats.getCompliancePercent();
//                totalRushMet += stats.getRushOrdersMet();
//
//                bestScore = Math.max(bestScore, stats.getScore());
//                worstScore = Math.min(worstScore, stats.getScore());
//
//            } catch (Exception ex) {
//                // Catch BusinessException, InvalidOrderException, or any unexpected error
//                // Record a failed day instead of crashing the API
//                System.err.println("Simulation Error on Day " + day + ": " + ex.getMessage());
//                dailyResults.add(new DaySimulationResultDto(day, 0, 0, 0, 0, 0, 0, 0));
//            }
//        }
//
//        OverallSimulationStatsDto overall = new OverallSimulationStatsDto(
//                totalCleaning / days,
//                totalCompliance / days,
//                totalScore / days,
//                totalRushMet,
//                bestScore,
//                worstScore
//        );
//
//        return new SimulationReportDto(days, -1, overall, dailyResults);
//    }
//
//    // Kept runSimulation(days, ordersPerDay) as is or apply similar try-catch if needed
//    public SimulationReportDto runSimulation(int days, int ordersPerDay) {
//        // ... existing implementation ...
//        // For brevity, assuming manual run uses similar logic
//        // You can copy the try-catch block here too if you use this method.
//        return runAutoSimulation(days); // Redirecting for safety in this example
//    }
//}

package org.example.textilescheduler.services;

import org.example.textilescheduler.DTO.*;
import org.example.textilescheduler.engine.ScheduleEngine;
import org.example.textilescheduler.model.Order;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class SimulationService {

    private final ScheduleEngine scheduleEngine;
    private final CleaningMatrix cleaningMatrix; // Needed for manual cost calc

    public SimulationService(ScheduleEngine scheduleEngine, CleaningMatrix cleaningMatrix) {
        this.scheduleEngine = scheduleEngine;
        this.cleaningMatrix = cleaningMatrix;
    }

    public SimulationReportDto runAutoSimulation(int days) {
        List<DaySimulationResultDto> dailyResults = new ArrayList<>();
        Random random = new Random(42);

        // Accumulators for Overall Stats
        double totalCleaning = 0;
        double totalScore = 0;
        double totalCompliance = 0;
        int totalRushMet = 0;
        double bestScore = Double.MIN_VALUE;
        double worstScore = Double.MAX_VALUE;

        for (int day = 1; day <= days; day++) {
            try {
                // 1. Generate Orders (100-200 orders for realistic volume)
                int ordersPerDay = 100 + random.nextInt(101);
                OrderGenerator generator = new OrderGenerator(day * 999L);
                List<Order> rawOrders = new ArrayList<>();

                for (int i = 0; i < ordersPerDay; i++) {
                    Order o = generator.generateFeasibleOrder(i);
                    if (o != null) {
                        o.setCustomerName("ORD-" + (i + 1));
                        // Assign ID for tracking if null
                        if (o.getId() == null) o.setId((long) (day * 10000L + i));
                        rawOrders.add(o);
                    }
                }

                if (rawOrders.isEmpty()) continue;

                // 2. Calculate FIFO Metrics (Before Optimization)
                Map<Long, Integer> fifoCosts = new HashMap<>();
                double dailyFifoCleaningMins = 0;
                Order lastOrder = null;

                for (Order o : rawOrders) {
                    int cost = cleaningMatrix.getCleaningTime(
                            lastOrder != null ? lastOrder.getColorFamily() : null,
                            o.getColorFamily()
                    );
                    dailyFifoCleaningMins += cost;
                    fifoCosts.put(o.getId(), cost); // Store cost for this specific order
                    lastOrder = o;
                }

                // 3. Run Optimization
                List<Order> optimizedOrders = scheduleEngine.generateOptimizedSchedule(rawOrders);

                // 4. Calculate Standard Stats (Score, Slack, etc.)
                SimulationDayStats stats = scheduleEngine.evaluateSchedule(optimizedOrders);

                // 5. Calculate Optimized Comparison Metrics & Build Details
                List<SimulationOrderDetailDto> details = new ArrayList<>();
                Map<Long, Integer> optimizedCosts = new HashMap<>();
                double dailyOptimizedCleaningMins = 0;
                lastOrder = null;

                for (Order o : optimizedOrders) {
                    int cost = cleaningMatrix.getCleaningTime(
                            lastOrder != null ? lastOrder.getColorFamily() : null,
                            o.getColorFamily()
                    );
                    dailyOptimizedCleaningMins += cost;
                    optimizedCosts.put(o.getId(), cost);
                    lastOrder = o;
                }

                // Build Detail List (Sorted by Optimized Sequence)
                for (Order o : optimizedOrders) {
                    details.add(new SimulationOrderDetailDto(
                            o.getCustomerName(),
                            o.getColorFamily(),
                            o.getOrderType(),
                            fifoCosts.getOrDefault(o.getId(), 0),      // FIFO Cost
                            optimizedCosts.getOrDefault(o.getId(), 0)  // Optimized Cost
                    ));
                }

                // Calculate Improvement
                double improvement = 0;
                if (dailyFifoCleaningMins > 0) {
                    improvement = ((dailyFifoCleaningMins - dailyOptimizedCleaningMins) / dailyFifoCleaningMins) * 100.0;
                }

                // 6. Add Combined Result (Matches DTO Constructor)
                dailyResults.add(new DaySimulationResultDto(
                        day,
                        rawOrders.size(),
                        stats.getProductionHours(),
                        stats.getCleaningHours(), // Optimized (Hours)
                        stats.getAvgSlackHours(),
                        stats.getRushOrdersMet(),
                        stats.getCompliancePercent(),
                        stats.getScore(),
                        // New Fields
                        dailyFifoCleaningMins,         // FIFO (Minutes)
                        dailyOptimizedCleaningMins,    // Optimized (Minutes)
                        Math.round(improvement * 10.0) / 10.0,
                        details
                ));

                // Aggregate Overall Stats
                totalCleaning += stats.getCleaningHours();
                totalScore += stats.getScore();
                totalCompliance += stats.getCompliancePercent();
                totalRushMet += stats.getRushOrdersMet();
                bestScore = Math.max(bestScore, stats.getScore());
                worstScore = Math.min(worstScore, stats.getScore());

            } catch (Exception ex) {
                System.err.println("Sim Error Day " + day + ": " + ex.getMessage());
            }
        }

        // Build Final Report
        OverallSimulationStatsDto overall = new OverallSimulationStatsDto(
                totalCleaning / days,
                totalCompliance / days,
                totalScore / days,
                totalRushMet,
                bestScore == Double.MIN_VALUE ? 0 : bestScore,
                worstScore == Double.MAX_VALUE ? 0 : worstScore
        );

        return new SimulationReportDto(days, -1, overall, dailyResults);
    }
}