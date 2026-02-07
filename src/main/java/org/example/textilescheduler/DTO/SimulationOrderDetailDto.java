package org.example.textilescheduler.DTO;


import lombok.AllArgsConstructor;
import lombok.Data;
import org.example.textilescheduler.model.ColorFamily;
import org.example.textilescheduler.model.OrderType;

@Data
@AllArgsConstructor
public class SimulationOrderDetailDto {
    private String orderId;
    private ColorFamily colorFamily;
    private OrderType orderType;
    private int fifoCleaningTime;      // Cost in original sequence
    private int optimizedCleaningTime; // Cost in optimized sequence
}