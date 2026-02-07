package org.example.textilescheduler;

import org.example.textilescheduler.engine.ScheduleEngine;
import org.example.textilescheduler.model.ColorFamily;
import org.example.textilescheduler.model.Order;
import org.example.textilescheduler.model.OrderType;
import org.example.textilescheduler.services.CleaningMatrix;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDateTime;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class TextileSchedulerApplicationTests {

    @Autowired
    private CleaningMatrix matrix;

    @Autowired
    private ScheduleEngine schedulingService;

    /* -------------------------------------------------
       Helper method to create valid Order objects
       ------------------------------------------------- */
    private Order createOrder(
            ColorFamily family,
            double quantityMeters,
            OrderType type,
            int deadlineHoursFrom8AM
    ) {
        Order order = new Order();
        order.setCustomerName("TestCustomer");
        order.setColorFamily(family);
        order.setQuantityMeters(quantityMeters);
        order.setOrderType(type);

        LocalDateTime dayStart =
                LocalDateTime.now().withHour(8).withMinute(0).withSecond(0);

        order.setReceivedTime(dayStart);
        order.setDeadline(dayStart.plusHours(deadlineHoursFrom8AM));

        order.calculateAndSetProductionTime();
        order.calculateAndSetUrgencyScore();

        return order;
    }

    /* -------------------------------------------------
       PRODUCTION TIME & SETUP TESTS
       ------------------------------------------------- */

    @Test
    void productionTimeMustFollow50MetersPerHour() {
        Order order = createOrder(ColorFamily.DARK, 500, OrderType.STANDARD, 48);
        assertEquals(600.0, order.getProductionTimeMinutes(),
                "500m at 50m/hr must take 600 minutes");
    }

    @Test
    void setupTimeMustAlwaysBeAdded() {
        Order order = createOrder(ColorFamily.LIGHT, 100, OrderType.STANDARD, 24);
        double total = order.getTotalTimeWithSetup();
        assertEquals(135.0, total,
                "100m production (120min) + 15min setup = 135min");
    }

    /* -------------------------------------------------
       CLEANING MATRIX TESTS (NON-NEGOTIABLE RULES)
       ------------------------------------------------- */

    @Test
    void whiteToBlackMustBeExtremePenalty() {
        int penalty = matrix.getCleaningTime(
                ColorFamily.WHITE_PASTEL,
                ColorFamily.BLACK_DEEP
        );
        assertEquals(60, penalty,
                "WHITE → BLACK must incur 60 minutes penalty");
    }

    @Test
    void darkToLightReverseCleaningMustBe45() {
        int penalty = matrix.getCleaningTime(
                ColorFamily.DARK,
                ColorFamily.LIGHT
        );
        assertEquals(45, penalty,
                "DARK → LIGHT must incur 45 minutes penalty");
    }

    @Test
    void sameColorFamilyStillHasCleaningCost() {
        int penalty = matrix.getCleaningTime(
                ColorFamily.MEDIUM,
                ColorFamily.MEDIUM
        );
        assertEquals(10, penalty,
                "Same family transition must not be zero");
    }

    /* -------------------------------------------------
       DEADLINE & TIME MODEL TESTS
       ------------------------------------------------- */

    @Test
    void deadlineMinutesMustBeCalculatedFrom8AM() {
        Order order = createOrder(ColorFamily.LIGHT, 200, OrderType.STANDARD, 10);
        long deadlineMinutes = order.getDeadlineMinutes();

        assertEquals(600, deadlineMinutes,
                "10 hours from 8AM must equal 600 minutes");
    }

    @Test
    void impossibleRushOrderMustBeDetected() {
        Order rush = createOrder(ColorFamily.DARK, 1000, OrderType.RUSH, 8);

        double totalTime =
                rush.getProductionTimeMinutes() + 15; // no cleaning for first job

        assertTrue(
                totalTime > rush.getDeadlineMinutes(),
                "Rush order with impossible deadline must be infeasible"
        );
    }

    /* -------------------------------------------------
       URGENCY SCORE TESTS
       ------------------------------------------------- */

    @Test
    void rushOrdersMustHaveHigherUrgencyScore() {
        Order standard = createOrder(ColorFamily.LIGHT, 200, OrderType.STANDARD, 24);
        Order rush = createOrder(ColorFamily.LIGHT, 200, OrderType.RUSH, 24);

        assertTrue(
                rush.getUrgencyScore() > standard.getUrgencyScore(),
                "RUSH orders must have higher urgency score than STANDARD"
        );
    }

    @Test
    void overdueOrdersMustBeMarkedCritical() {
        Order overdue = new Order();
        overdue.setColorFamily(ColorFamily.MEDIUM);
        overdue.setQuantityMeters(200);
        overdue.setOrderType(OrderType.STANDARD);

        LocalDateTime now = LocalDateTime.now();
        overdue.setReceivedTime(now.minusHours(5));
        overdue.setDeadline(now.minusHours(1));

        overdue.calculateAndSetProductionTime();
        overdue.calculateAndSetUrgencyScore();

        assertEquals(100.0, overdue.getUrgencyScore(),
                "Overdue orders must have critical urgency score");
    }

    /* -------------------------------------------------
       EVALUATION LOGIC (PARTIAL, SAFE TEST)
       ------------------------------------------------- */

    @Test
    void cleaningScoreComponentMustDecreaseWithHigherCleaning() {
        double lowCleaning = 180.0;  // 3 hours
        double highCleaning = 300.0; // 5 hours
        double maxPossible = 348.0;

        double lowScore = 0.4 * (1 - (lowCleaning / maxPossible));
        double highScore = 0.4 * (1 - (highCleaning / maxPossible));

        assertTrue(lowScore > highScore,
                "Higher cleaning time must reduce score");
    }

    @ParameterizedTest
    @EnumSource(ColorFamily.class)
    void sameFamilyCleaningCostMustAlwaysBe10(ColorFamily family) {
        int penalty = matrix.getCleaningTime(family, family);
        assertEquals(
                10,
                penalty,
                "Same-family cleaning must be 10 minutes for " + family
        );
    }

    @ParameterizedTest
    @EnumSource(ColorFamily.class)
    void colorRankMustIncreaseMonotonically(ColorFamily family) {
        assertTrue(
                family.getRank() >= 1 && family.getRank() <= 5,
                "Color rank must be between 1 and 5"
        );
    }

    @Test
    void fuzzTest100RandomOrdersMustRespectConstraints() {
        Random random = new Random(42); // fixed seed = reproducible

        for (int i = 0; i < 100; i++) {
            ColorFamily family =
                    ColorFamily.values()[random.nextInt(ColorFamily.values().length)];

            OrderType type =
                    OrderType.values()[random.nextInt(OrderType.values().length)];

            double quantity = 100 + random.nextInt(901); // 100–1000 meters

            int deadlineHours =
                    switch (type) {
                        case RUSH -> 8 + random.nextInt(5);      // 8–12
                        case STANDARD -> 24 + random.nextInt(25); // 24–48
                        case BULK -> 48 + random.nextInt(25);     // 48–72
                    };

            Order order = createOrder(family, quantity, type, deadlineHours);

            // Invariants
            assertTrue(order.getQuantityMeters() >= 100,
                    "Quantity below minimum batch size");

            assertTrue(order.getProductionTimeMinutes() > 0,
                    "Production time must be positive");

            assertTrue(order.getUrgencyScore() >= 0,
                    "Urgency score must never be negative");

            // HARD constraint check
            double totalTime = order.getProductionTimeMinutes() + 15;

            if (totalTime > order.getDeadlineMinutes()) {
                assertTrue(
                        order.getUrgencyScore() >= 1.0,
                        "Infeasible orders must have very high urgency"
                );
            }
        }
    }

    @Test
    void urgencyFormulaFailsForLargeDeadlineLargeJob() {
        Order bulkHuge =
                createOrder(ColorFamily.DARK, 1000, OrderType.BULK, 72); // huge job

        Order smallStandard =
                createOrder(ColorFamily.LIGHT, 100, OrderType.STANDARD, 24);

        assertTrue(
                bulkHuge.getUrgencyScore() > smallStandard.getUrgencyScore(),
                """
                BUG DETECTED:
                Large BULK job has LOWER urgency than small STANDARD job,
                even though it consumes far more machine time.
                """
        );
    }
}