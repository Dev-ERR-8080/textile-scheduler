package org.example.textilescheduler.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.textilescheduler.exception.InvalidOrderException;

import java.time.Duration;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String customerName;

    @Enumerated(EnumType.STRING)
    private ColorFamily colorFamily;

    @Min(100)
    private double quantityMeters; // Range 100-1000

    @Enumerated(EnumType.STRING)
    private OrderType orderType;

    private LocalDateTime receivedTime;
    private LocalDateTime deadline;

    // New Fields for Calculation
    private double productionTimeMinutes;
    private double urgencyScore;

    private Double finishTimeMinutes;
    public void calculateAndSetUrgencyScore() {

        long deadlineMins = getDeadlineMinutes();

        // VALIDATION: Production time cannot exceed deadline!
        if (this.productionTimeMinutes > deadlineMins && deadlineMins > 0) {
            throw new InvalidOrderException("Order " + id + " is impossible: Production time ("
                    + productionTimeMinutes + "m) exceeds deadline window (" + deadlineMins + "m)");
        }

        // 1️⃣ TRUE overdue check must be against NOW
        if (deadline.isBefore(LocalDateTime.now())) {
            this.urgencyScore = 100.0;
            return;
        }

        // 2️⃣ Time remaining from NOW (not from 8AM)
        long minutesToDeadline =
                Duration.between(LocalDateTime.now(), deadline).toMinutes();

        // Defensive safety
        if (minutesToDeadline <= 0) {
            this.urgencyScore = 100.0;
            return;
        }

        // 3️⃣ Normal urgency calculation
        this.urgencyScore = this.productionTimeMinutes / minutesToDeadline;

        // 4️⃣ RUSH premium
        if (this.orderType == OrderType.RUSH) {
            this.urgencyScore *= 1.3;
        }
    }

    public long getDeadlineMinutes() {
        if (deadline == null) return 0;

        // Assuming production day starts at 8:00 AM today
        LocalDateTime dayStart = LocalDateTime.now().withHour(8).withMinute(0).withSecond(0);
        return Duration.between(dayStart, deadline).toMinutes();
    }

    // Implementation of non-negotiable parameters
    public double getProductionTimeMinutes() {
        return (this.quantityMeters / 50.0) * 60.0; // 50m/hr speed
    }

    public double getTotalTimeWithSetup() {
        return getProductionTimeMinutes() + 15.0; // 15 min fixed setup
    }

    public void calculateAndSetProductionTime() {
        this.productionTimeMinutes = (this.quantityMeters / 50.0) * 60.0;
    }
}
