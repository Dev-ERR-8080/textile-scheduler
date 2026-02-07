package org.example.textilescheduler.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class OverallSimulationStatsDto {

    private double avgCleaningHours;
    private double avgCompliancePercent;
    private double avgScore;

    private int totalRushOrdersMet;

    private double bestDayScore;
    private double worstDayScore;
}