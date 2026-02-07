package org.example.textilescheduler.DTO;


import lombok.AllArgsConstructor;
import lombok.Data;
import org.example.textilescheduler.model.Order;

import java.util.List;

@Data
@AllArgsConstructor
public class ScheduleResponseDto {
    private List<Order> optimizedSequence;
    private double efficiencyScore;
    private double totalCleaningTime;
    private int deadlineComplianceRate; // Goal: 97% [cite: 58]
}