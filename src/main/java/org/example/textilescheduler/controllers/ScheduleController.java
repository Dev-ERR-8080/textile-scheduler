//package org.example.textilescheduler.controllers;
//
//import org.example.textilescheduler.DTO.ScheduleResponseDto;
//import org.example.textilescheduler.engine.ScheduleEngine;
//import org.example.textilescheduler.model.Order;
//import org.example.textilescheduler.repository.OrderRepository;
//import org.example.textilescheduler.services.CleaningMatrix;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.List;
//
//@RestController
//@RequestMapping("/api/schedule")
//public class ScheduleController {
//
//    private final ScheduleEngine scheduleEngine;
//    private final OrderRepository orderRepository;
//    private final CleaningMatrix cleaningMatrix;
//
//    public ScheduleController(ScheduleEngine scheduleEngine,
//                              OrderRepository orderRepository,
//                              CleaningMatrix cleaningMatrix) {
//        this.scheduleEngine = scheduleEngine;
//        this.orderRepository = orderRepository;
//        this.cleaningMatrix = cleaningMatrix;
//    }
//
//    @PostMapping("/optimize")
//    public ScheduleResponseDto generateSchedule() {
//        List<Order> orders = orderRepository.findAll();
//        List<Order> optimizedList = scheduleEngine.generateOptimizedSchedule(orders);
//        return buildResponse(optimizedList);
//    }
//
//    private ScheduleResponseDto buildResponse(List<Order> schedule) {
//        double totalCleaningTime = 0;
//        double totalSlackHours = 0;
//        int rushBonusCount = 0;
////        double currentTime = 480; // Start at 8:00 AM (480 mins) [cite: 29]
//        double currentTime = 0; // Start at 8:00 AM (480 mins) [cite: 29]
//
//        Order lastOrder = null;
//
//        for (Order order : schedule) {
//            // 1. Calculate Transition Penalty [cite: 28]
//            double cleaning = cleaningMatrix.getCleaningTime(
//                    lastOrder != null ? lastOrder.getColorFamily() : null,
//                    order.getColorFamily()
//            );
//            totalCleaningTime += cleaning;
//
//            // 2. Production Time (Qty/50 * 60) + 15 min Setup [cite: 29]
//            double duration = order.getProductionTimeMinutes() + 15;
//            currentTime += (cleaning + duration);
//
//            // 3. Slack Calculation [cite: 24, 55]
//            // Assuming deadline is stored as minutes from start of day
//            double slack = order.getDeadlineMinutes() - currentTime;
//            totalSlackHours += Math.max(0, slack / 60.0);
//
//            // 4. Rush Bonus (If completed within 8-12h) [cite: 30, 57]
//            if (order.getOrderType().name().equals("RUSH") && currentTime <= 1200) {
//                rushBonusCount++;
//            }
//
//            lastOrder = order;
//        }
//
//        // Evaluation Function
//        // Score = 40% Cleaning + 30% Slack + 20% Profit (Position) + 10% Rush
//        double maxPossibleCleaning = 348.0; // 5.8 hours [cite: 58]
//        double score = (0.4 * (1 - totalCleaningTime / maxPossibleCleaning)) +
//                (0.3 * (totalSlackHours / (schedule.size() * 10))) +
//                (0.1 * (rushBonusCount / (double)schedule.size()));
//
//        return new ScheduleResponseDto(
//                schedule,
//                score * 100,
//                totalCleaningTime,
//                calculateCompliance(schedule, currentTime)
//        );
//    }
//
//    private int calculateCompliance(List<Order> schedule, double finalTime) {
//        // Expected result: 97% [cite: 58]
//        return finalTime <= 1440 ? 100 : 0; // Simplified for 12 midnight deadline [cite: 29]
//    }
//}



package org.example.textilescheduler.controllers;

import org.example.textilescheduler.DTO.ScheduleResponseDto;
import org.example.textilescheduler.engine.ScheduleEngine;
import org.example.textilescheduler.model.Order;
import org.example.textilescheduler.model.OrderType;
import org.example.textilescheduler.repository.OrderRepository;
import org.example.textilescheduler.services.CleaningMatrix;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/schedule")
public class ScheduleController {

    private final ScheduleEngine scheduleEngine;
    private final OrderRepository orderRepository;
    private final CleaningMatrix cleaningMatrix;

    // Hard Constraint: 16 hours * 60 minutes = 960 minutes production window
    private static final double MAX_PRODUCTION_MINUTES = 960.0;
    // Estimated Max Cleaning Time for normalization (Worst case FIFO ~ 5.8 hours)
    private static final double MAX_POSSIBLE_CLEANING_MINUTES = 348.0;

    public ScheduleController(ScheduleEngine scheduleEngine,
                              OrderRepository orderRepository,
                              CleaningMatrix cleaningMatrix) {
        this.scheduleEngine = scheduleEngine;
        this.orderRepository = orderRepository;
        this.cleaningMatrix = cleaningMatrix;
    }

    @PostMapping("/optimize")
    public ScheduleResponseDto generateSchedule() {
        List<Order> orders = orderRepository.findAll();

        // 1. Run the Engine
        List<Order> optimizedList = scheduleEngine.generateOptimizedSchedule(orders);

        // 2. Calculate Strict Evaluation Metrics
        return buildResponse(optimizedList);
    }

    private ScheduleResponseDto buildResponse(List<Order> schedule) {
        double totalCleaningTime = 0;
        double totalSlackHours = 0;
        int rushOrdersMetEarly = 0;
        int totalRushOrders = 0;
        int deadlineMetCount = 0;

        // FIX 1: Time starts at 0 (Relative to 8:00 AM)
        double currentTime = 0.0;

        Order lastOrder = null;

        for (Order order : schedule) {
            // FIX 2: Null Safe Cleaning Calculation
            // If lastOrder is null (first job), cleaning time is 0 (or setup only)
            double cleaning = 0;
            if (lastOrder != null) {
                cleaning = cleaningMatrix.getCleaningTime(lastOrder.getColorFamily(), order.getColorFamily());
            }
            totalCleaningTime += cleaning;

            // Production + Fixed Setup
            double duration = order.getProductionTimeMinutes() + 15.0;

            // Advance Clock
            currentTime += (cleaning + duration);

            // Record Finish Time for Frontend
            order.setFinishTimeMinutes(currentTime);

            // FIX 3: Correct Slack Calculation (Relative Deadline - Relative Finish)
            double deadlineMins = order.getDeadlineMinutes(); // e.g., 600 (10 hours)
            double slack = deadlineMins - currentTime;

            // Only count positive slack (time saved)
            if (slack >= 0) {
                totalSlackHours += (slack / 60.0);
                deadlineMetCount++; // FIX 6: Real Compliance Check
            }

            // FIX 4: Real Rush Bonus Logic
            // Bonus if RUSH order is met AND has at least 1 hour of slack (finished early)
            if (order.getOrderType() == OrderType.RUSH) {
                totalRushOrders++;
                if (slack >= 60.0) {
                    rushOrdersMetEarly++;
                }
            }

            lastOrder = order;
        }

        // --- SCORING CALCULATION ---

        // Component 1: Cleaning Efficiency (40%)
        // 1.0 means 0 cleaning time. 0.0 means max cleaning time.
        double cleaningScore = 1.0 - Math.min(1.0, totalCleaningTime / MAX_POSSIBLE_CLEANING_MINUTES);

        // Component 2: Deadline Slack (30%)
        // Normalized: Avg slack per order. Target: 2 hours avg slack = 100%
        double avgSlackHours = schedule.isEmpty() ? 0 : totalSlackHours / schedule.size();
        double slackScore = Math.min(1.0, avgSlackHours / 2.0);

        // Component 3: Profit Weighted Position (20%) - THE MISSING FIX
        double profitScore = calculateProfitWeightedScore(schedule);

        // Component 4: Rush Bonus (10%)
        double rushScore = totalRushOrders == 0 ? 1.0 : (double) rushOrdersMetEarly / totalRushOrders;

        // Final Weighted Score
        double finalScore = (0.4 * cleaningScore) +
                (0.3 * slackScore) +
                (0.2 * profitScore) +
                (0.1 * rushScore);

        // Compliance Rate
        double complianceRate = schedule.isEmpty() ? 100.0 :
                ((double) deadlineMetCount / schedule.size()) * 100.0;

        return new ScheduleResponseDto(
                schedule,
                finalScore * 100.0,
                totalCleaningTime,
                (int) complianceRate
        );
    }

    /**
     * Calculates a 0-1 score based on how well high-profit orders are prioritized.
     * Uses a normalized "Weighted Position" metric.
     */
    private double calculateProfitWeightedScore(List<Order> schedule) {
        if (schedule.isEmpty()) return 0.0;

        double currentWeightedSum = 0;
        double maxWeightedSum = 0;
        int n = schedule.size();

        // Calculate actual weighted position
        // Order at index 0 gets weight N, index 1 gets N-1...
        for (int i = 0; i < n; i++) {
            double profitValue = getProfitValue(schedule.get(i).getOrderType());
            currentWeightedSum += profitValue * (n - i);
        }

        // Calculate theoretical MAX weighted sum (Perfect Sorting)
        List<Order> sortedByProfit = schedule.stream()
                .sorted(Comparator.comparingDouble((Order o) -> getProfitValue(o.getOrderType())).reversed())
                .collect(Collectors.toList());

        for (int i = 0; i < n; i++) {
            double profitValue = getProfitValue(sortedByProfit.get(i).getOrderType());
            maxWeightedSum += profitValue * (n - i);
        }

        // Avoid division by zero
        if (maxWeightedSum == 0) return 0.0;

        return currentWeightedSum / maxWeightedSum;
    }

    private double getProfitValue(OrderType type) {
        return switch (type) {
            case RUSH -> 1.30;     // 30% Premium
            case STANDARD -> 1.0;
            case BULK -> 0.95;     // 5% Discount
        };
    }
}