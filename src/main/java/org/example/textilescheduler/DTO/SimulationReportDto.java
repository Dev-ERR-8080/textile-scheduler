package org.example.textilescheduler.DTO;


import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class SimulationReportDto {

    private int daysSimulated;
    private int ordersPerDay;

    private OverallSimulationStatsDto overallStats;
    private List<DaySimulationResultDto> dailyStats;
}