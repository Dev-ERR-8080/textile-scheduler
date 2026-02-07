package org.example.textilescheduler.controllers;

import org.example.textilescheduler.DTO.SimulationReportDto;
import org.example.textilescheduler.services.SimulationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/simulation")
public class SimulationController {

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    @PostMapping("/run")
    public ResponseEntity<SimulationReportDto> runSimulation() {

        // Fixed simulation window
        int days = 25;

        SimulationReportDto report =
                simulationService.runAutoSimulation(days);

        return ResponseEntity.ok(report);
    }
}