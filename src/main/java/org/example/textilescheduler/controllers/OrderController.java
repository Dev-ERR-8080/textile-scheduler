package org.example.textilescheduler.controllers;


import org.example.textilescheduler.DTO.OrderRequestDto;
import org.example.textilescheduler.model.Order;
import org.example.textilescheduler.repository.OrderRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderRepository orderRepository;

    public OrderController(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @PostMapping("/batch")
    public ResponseEntity<List<Order>> uploadOrders(
            @RequestBody List<OrderRequestDto> requests
    ) {

        List<Order> orders = requests.stream().map(req -> {
            Order o = new Order();
            o.setCustomerName(req.getCustomerName());
            o.setColorFamily(req.getColorFamily());
            o.setQuantityMeters(req.getQuantityMeters());
            o.setOrderType(req.getOrderType());
            o.setReceivedTime(req.getReceivedTime());
            o.setDeadline(req.getDeadline());

            o.calculateAndSetProductionTime();
            o.calculateAndSetUrgencyScore();

            return o;
        }).toList();

        return ResponseEntity.ok(orderRepository.saveAll(orders));
    }

    @GetMapping("/test")
    public ResponseEntity<String> testing(){
        return ResponseEntity.ok("Hello from order controller");
    }

    @GetMapping
    public ResponseEntity<List<Order>> getAllOrders() {
        List<Order> orders = orderRepository.findAll();
        return ResponseEntity.ok(orders);
    }
}