package org.example.textilescheduler.DTO;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.textilescheduler.model.ColorFamily;
import org.example.textilescheduler.model.OrderType;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderRequestDto {

    private String customerName;
    private ColorFamily colorFamily;
    private double quantityMeters;
    private OrderType orderType;
    private LocalDateTime receivedTime;
    private LocalDateTime deadline;

}