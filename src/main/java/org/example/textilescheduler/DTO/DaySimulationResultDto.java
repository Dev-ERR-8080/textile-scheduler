package org.example.textilescheduler.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DaySimulationResultDto {
    // --- Original Stats ---
    private int day;
    private int totalOrders;
    private double productionHours;
    private double cleaningHours;
    private double avgSlackHours;
    private int rushOrdersMet;
    private int compliancePercent;
    private double score;

    // --- New Comparison Stats ---
    private double fifoCleaningMinutes;
    private double optimizedCleaningMinutes;
    private double improvementPercent;

    // --- Detailed Drill-Down ---
    private List<SimulationOrderDetailDto> orderDetails;
}