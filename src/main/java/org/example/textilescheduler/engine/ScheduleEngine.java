package org.example.textilescheduler.engine;

import org.example.textilescheduler.DTO.SimulationDayStats;
import org.example.textilescheduler.model.ColorFamily;
import org.example.textilescheduler.model.Order;
import org.example.textilescheduler.model.OrderType;
import org.example.textilescheduler.services.CleaningMatrix;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class ScheduleEngine {

    private final CleaningMatrix cleaningMatrix;
    private static final double MAX_POSSIBLE_CLEANING_MINUTES = 348.0;

    public ScheduleEngine(CleaningMatrix cleaningMatrix) {
        this.cleaningMatrix = cleaningMatrix;
    }

    public List<Order> generateOptimizedSchedule(List<Order> rawOrders) {
        List<Order> unscheduled = new ArrayList<>(rawOrders);
        List<Order> schedule = new ArrayList<>();
        ColorFamily lastColor = null;

        while (!unscheduled.isEmpty()) {
            Order nextOrder = findBestNextOrder(unscheduled, lastColor);
            schedule.add(nextOrder);
            unscheduled.remove(nextOrder);
            lastColor = nextOrder.getColorFamily();
        }
        return performSimulatedAnnealing(schedule);
    }

    private Order findBestNextOrder(List<Order> options, ColorFamily lastColor) {
        return options.stream()
                .min(Comparator.comparingInt((Order o) ->
                                cleaningMatrix.getCleaningTime(lastColor, o.getColorFamily()))
                        .thenComparing(Order::getDeadline))
                .orElse(options.get(0));
    }

    private List<Order> performSimulatedAnnealing(List<Order> schedule) {
        Random rand = new Random();
        List<Order> bestSchedule = new ArrayList<>(schedule);

        for (int i = 0; i < 100; i++) {
            int idx1 = rand.nextInt(bestSchedule.size());
            int idx2 = rand.nextInt(bestSchedule.size());
            Collections.swap(bestSchedule, idx1, idx2);
            if (!isValid(bestSchedule)) {
                Collections.swap(bestSchedule, idx1, idx2);
            }
        }
        return bestSchedule;
    }

    private boolean isValid(List<Order> schedule) {
        double currentTime = 0;
        for (Order o : schedule) {
            currentTime += cleaningMatrix.getCleaningTime(null, o.getColorFamily());
            currentTime += o.getTotalTimeWithSetup();
            if (currentTime > 960) return false;
        }
        return true;
    }

    public SimulationDayStats evaluateSchedule(List<Order> schedule) {
        double totalCleaningMinutes = 0;
        double totalProductionMinutes = 0;
        double totalSlackHours = 0;
        int rushOrdersMet = 0;
        int metDeadlines = 0;

        double currentTime = 0;
        Order lastOrder = null;

        for (Order order : schedule) {
            // 1. Cleaning
            if (lastOrder != null) {
                double cleaning = cleaningMatrix.getCleaningTime(lastOrder.getColorFamily(), order.getColorFamily());
                totalCleaningMinutes += cleaning;
                currentTime += cleaning;
            }

            // 2. Production
            double duration = order.getTotalTimeWithSetup();
            totalProductionMinutes += order.getProductionTimeMinutes();
            currentTime += duration;

            // 3. Slack
            double slackMinutes = order.getDeadlineMinutes() - currentTime;
            if (slackMinutes >= 0) {
                metDeadlines++;
                totalSlackHours += (slackMinutes / 60.0);
            }

            // 4. Rush Bonus (Strict: Met Deadline AND Early)
            if (order.getOrderType() == OrderType.RUSH) {
                if (slackMinutes >= 60.0) { // Bonus logic alignment
                    rushOrdersMet++;
                }
            }
            lastOrder = order;
        }

        int compliancePercent = schedule.isEmpty() ? 100 : (int) ((metDeadlines * 100.0) / schedule.size());

        // --- SCORING ---
        double cleaningComponent = 0.4 * (1 - Math.min(1.0, totalCleaningMinutes / MAX_POSSIBLE_CLEANING_MINUTES));

        // Target: 2 hours avg slack = 100%
        double avgSlackHours = schedule.isEmpty() ? 0 : totalSlackHours / schedule.size();
        double slackComponent = 0.3 * Math.min(1.0, avgSlackHours / 2.0);

        // Normalized Profit Score (Matching Controller Logic)
        double profitScore = 0.2 * calculateProfitWeightedScore(schedule);

        // Rush Score
        long totalRush = schedule.stream().filter(o -> o.getOrderType() == OrderType.RUSH).count();
        double rushComponent = totalRush == 0 ? 0.1 : 0.1 * ((double) rushOrdersMet / totalRush);

        double score = (cleaningComponent + slackComponent + profitScore + rushComponent) * 100;

        return new SimulationDayStats(
                totalProductionMinutes / 60.0,
                totalCleaningMinutes / 60.0,
                totalSlackHours / schedule.size(),
                rushOrdersMet,
                compliancePercent,
                score
        );
    }

    // Exact logic from Controller for consistency
    private double calculateProfitWeightedScore(List<Order> schedule) {
        if (schedule.isEmpty()) return 0.0;
        double currentWeightedSum = 0;
        double maxWeightedSum = 0;
        int n = schedule.size();

        for (int i = 0; i < n; i++) {
            currentWeightedSum += getProfitValue(schedule.get(i).getOrderType()) * (n - i);
        }

        List<Order> sorted = schedule.stream()
                .sorted(Comparator.comparingDouble((Order o) -> getProfitValue(o.getOrderType())).reversed())
                .collect(Collectors.toList());

        for (int i = 0; i < n; i++) {
            maxWeightedSum += getProfitValue(sorted.get(i).getOrderType()) * (n - i);
        }

        return maxWeightedSum == 0 ? 0.0 : currentWeightedSum / maxWeightedSum;
    }

    private double getProfitValue(OrderType type) {
        return switch (type) {
            case RUSH -> 1.30;
            case STANDARD -> 1.0;
            case BULK -> 0.95;
        };
    }
}