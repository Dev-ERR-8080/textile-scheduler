package org.example.textilescheduler.DTO;


import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SimulationDayStats {

    private double productionHours;
    private double cleaningHours;

    private double avgSlackHours;

    private int rushOrdersMet;
    private int compliancePercent;

    private double score;
}