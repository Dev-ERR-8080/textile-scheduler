package org.example.textilescheduler.services;

import org.example.textilescheduler.model.ColorFamily;
import org.example.textilescheduler.model.Order;
import org.example.textilescheduler.model.OrderType;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Random;

public class OrderGenerator {

    private final Random random;

    public OrderGenerator(long seed) {
        this.random = new Random(seed); // reproducible
    }

    public Order generateOrder(int index) {
        OrderType type = pickOrderType();
        ColorFamily color = ColorFamily.values()[random.nextInt(ColorFamily.values().length)];

        LocalDateTime dayStart = LocalDateTime.now().withHour(8).withMinute(0).withSecond(0);

        int deadlineHours = switch (type) {
            case RUSH -> 8 + random.nextInt(5);       // 8–12 hours
            case STANDARD -> 24 + random.nextInt(25); // 24–48 hours
            case BULK -> 48 + random.nextInt(25);     // 48–72 hours
        };

        LocalDateTime deadline = dayStart.plusHours(deadlineHours);

        // --- SMART QUANTITY GENERATION (Fixes "Impossible Order" Crash) ---
        // 1. Calculate max minutes available (Min of Deadline or 16-hour day)
        long deadlineMins = Duration.between(dayStart, deadline).toMinutes();
        double maxTimeWindow = Math.min(deadlineMins, 960.0); // Hard cap: 16 hours (960 min)

        // 2. Subtract Setup Time (15 min)
        double maxProductionMinutes = maxTimeWindow - 15.0;

        // 3. Convert to Max Quantity (Meters)
        // Rate: 50m/hr = 0.833 m/min.  (Time = Qty/50 * 60  =>  Qty = Time * 50/60)
        double maxFeasibleQty = (maxProductionMinutes * 50.0) / 60.0;

        // 4. Cap at 1000m (Problem Statement Max) and ensure Min 100m
        double safeMax = Math.min(maxFeasibleQty, 1000.0);

        // Safety: If window is too small for even 100m (requires 135 min), force min 100.
        // (Note: Min rush deadline is 8h=480m, so 100m is always safe).
        if (safeMax < 100) safeMax = 100;

        // 5. Generate random quantity within SAFE limits
        double quantity = 100 + random.nextInt((int) (safeMax - 100 + 1));

        Order order = new Order();
        order.setCustomerName("SIM-" + index);
        order.setColorFamily(color);
        order.setQuantityMeters(quantity);
        order.setOrderType(type);
        order.setReceivedTime(dayStart);
        order.setDeadline(deadline);

        // Now safe to call, will not throw InvalidOrderException
        order.calculateAndSetProductionTime();
        order.calculateAndSetUrgencyScore();

        return order;
    }

    private OrderType pickOrderType() {
        int r = random.nextInt(100);
        if (r < 20) return OrderType.RUSH;
        if (r < 70) return OrderType.STANDARD;
        return OrderType.BULK;
    }

    public Order generateFeasibleOrder(int index) {
        // Since generateOrder is now smart, we don't need a retry loop for feasibility
        // but we keep the method signature for compatibility.
        return generateOrder(index);
    }
}